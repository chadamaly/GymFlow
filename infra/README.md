# GymFlow – Infrastructure

This folder contains everything needed to build, configure and run the GymFlow platform
on vSphere: VM provisioning, configuration (Ansible), Kubernetes manifests (K3s)
and the Dockerfile template used by the microservices. The CI/CD workflows live in
`/.github/workflows` at the root of the repository.

**Principle: infrastructure as code.** Except for the two bootstrap machines (vm-router and
vm-devops), nothing is configured by hand: everything is described in this repository and
can be rebuilt with a few commands.

---

## 1. Architecture overview

```
                      School network "LAN" (172.31.248.0/21, DHCP)
                 users / admin PC · vCenter · gateway + DNS 172.31.251.249
                                         │
                               ┌─────────┴─────────┐
                               │     vm-router     │  ens160: 172.31.252.177 (school DHCP)
                               │ NAT + nftables FW │  ens192: 10.10.0.1
                               └─────────┬─────────┘  :80/:443 -> VIP · :2222 -> vm-devops:22
                                         │
             Private network "LAN GymFlow" (10.10.0.0/24, isolated vSwitch on esx4)
 ┌────────────┬─────────────────┬────────┴────────┬──────────────────────┬────────────┐
 vm-devops    vm-lb1 / vm-lb2   VIP 10.10.0.10    vm-k3s-master          vm-k3s-worker1/2   vm-db
 10.10.0.5    .11 / .12         (Keepalived)      .21                    .22 / .23          .31
 Ansible      HAProxy                             K3s API :6443          pods + Kong :30080 PostgreSQL 18
 GH runner
```

**Path of a user request**

```
Browser ─https:443─> vm-router ─DNAT─> VIP 10.10.0.10 ─> HAProxy (TLS ends here)
        ─http:30080─> Kong on a worker ─> /api/<service>/... ─> service pod ─> vm-db / Kafka / Keycloak
```

**Path of a code change**

```
git push / PR ─> CI (GitHub runners): build + tests + Docker build
merge to main ─> CD: images built on GitHub, pushed to GHCR
               ─> self-hosted runner on vm-devops: kubectl apply ─> K3s rolls out the new version
```

---

## 2. Machines

All VMs run on **esx4**, datastore **DS5 - Ing3**, folder **TP PAAS / GymFlow**, cloned from the
template **gymflow-template** (Ubuntu 26.04.1, user `gymflow` with passwordless sudo).

| VM | IP | vCPU / RAM | Role | Created by |
|---|---|---|---|---|
| vm-router | 10.10.0.1 + 172.31.x.x (DHCP) | 1 / 1 GB | NAT, firewall, port forwarding | hand |
| vm-devops | 10.10.0.5 | 2 / 4 GB | bastion: Ansible, kubectl, helm, GitHub runner | hand |
| vm-lb1 | 10.10.0.11 | 1 / 1 GB | HAProxy + Keepalived (MASTER) | `provision.yml` |
| vm-lb2 | 10.10.0.12 | 1 / 1 GB | HAProxy + Keepalived (BACKUP) | `provision.yml` |
| *VIP* | 10.10.0.10 | – | virtual IP of the load balancers | Keepalived |
| vm-k3s-master | 10.10.0.21 | 2 / 4 GB | K3s control plane (API :6443) | `provision.yml` |
| vm-k3s-worker1 | 10.10.0.22 | 4 / 8 GB | application pods | `provision.yml` |
| vm-k3s-worker2 | 10.10.0.23 | 4 / 8 GB | application pods | `provision.yml` |
| vm-db | 10.10.0.31 | 2 / 4 GB | PostgreSQL 18, one database per service | `provision.yml` |

## 3. Where each component runs

| Component | How | Where | Why |
|---|---|---|---|
| Microservices, Kong, Kafka, Keycloak | containers (pods) | K3s workers | self-healing, scaling, simple deployments |
| K3s | binary + systemd | master + workers | the container engine itself |
| HAProxy + Keepalived | apt + systemd | vm-lb1, vm-lb2 | entry point must survive a cluster failure |
| PostgreSQL 18 | apt + systemd | vm-db | data kept outside the cluster (persistence, backups) |
| nftables | apt + systemd | vm-router | NAT and firewall between school and private network |
| Ansible, kubectl, Helm, GitHub runner | installed | vm-devops | single administration point (bastion) |

K3s uses **containerd** (not Docker) to run containers. Docker is only installed on vm-devops
to build or test an image by hand.

---

## 4. Repository layout

```
infra/
├── README.md                    this file
├── ansible/
│   ├── ansible.cfg              Ansible settings (inventory, vault password file, sudo)
│   ├── inventory/hosts.ini      the VMs and their groups (lb, k3s_master, k3s_workers, db, devops)
│   ├── group_vars/all/
│   │   ├── vars.yml             shared settings: network, services, versions, GitHub
│   │   ├── vmware.yml           vCenter settings + list of VMs to create
│   │   ├── vault.yml.example    list of secrets (template)
│   │   └── vault.yml            real secrets, ENCRYPTED, only on vm-devops (never committed)
│   ├── provision.yml            creates the VMs on vCenter from the template
│   ├── templates/bootstrap.sh.j2  first-boot script run inside each new VM (via VMware Tools)
│   ├── site.yml                 configures every VM and deploys the platform
│   └── roles/
│       ├── common               hostname, packages, /etc/hosts, SSH hardening, swap off
│       ├── docker               Docker on vm-devops
│       ├── devops_tools         kubectl + Helm on vm-devops
│       ├── postgres             PostgreSQL, network access, one user + database per service
│       ├── k3s_server           K3s control plane, kubeconfig copied to vm-devops
│       ├── k3s_agent            joins the workers to the cluster
│       ├── haproxy              TLS entry point, round robin to Kong
│       ├── keepalived           virtual IP and fail-over between lb1 and lb2
│       ├── k8s_platform         Kong (Helm), namespace, ConfigMap, DB secrets, Kafka, Keycloak
│       └── gh_runner            GitHub Actions self-hosted runner (systemd service)
├── k8s/
│   ├── platform/                shared platform: namespace, Kafka, Keycloak, Kong settings + plugins
│   └── apps/                    one manifest per microservice (Deployment + Service + Ingress),
│                                _template.yaml for new services, hpa-qrcode.yaml (autoscaling)
└── templates/                   Dockerfile + .dockerignore template for Spring Boot services

/.github/workflows/ci.yml        CI: build + tests on every Pull Request
/.github/workflows/cd.yml        CD: images to GHCR + deployment on every push to main
/<service>/Dockerfile            one per microservice (copied from infra/templates)
```

---

## 5. Network and security

### Networks
- **School LAN** (`172.31.248.0/21`, VLAN 100)
- **LAN GymFlow** (`10.10.0.0/24`): standard vSwitch **without physical uplink** on esx4.
  Only our VMs are on it, so nothing leaks to or from the school network except through vm-router.
  Consequence: every GymFlow VM must stay on **esx4**.

### vm-router (configured by hand)
- `net.ipv4.ip_forward=1` (`/etc/sysctl.d/99-router.conf`)
- `/etc/netplan/60-gymflow.yaml`: ens160 in DHCP (school side), ens192 static `10.10.0.1/24`
- `/etc/nftables.conf`:
  - **masquerade** on ens160: private VMs reach the Internet with the router's address
  - **DNAT** `80, 443 -> 10.10.0.10` (website) and `2222 -> 10.10.0.5:22` (bastion SSH)
  - filter policy **drop**: only SSH to the router, private-network traffic, outgoing traffic
    from the private network and the DNAT flows are allowed

### Access
| What | How |
|---|---|
| vm-devops (bastion) | `ssh -o ServerAliveInterval=30 -p 2222 gymflow@<router school IP>` |
| vm-router | `ssh gymflow@<router school IP>` |
| other VMs | from vm-devops: `ssh vm-db`, `ssh vm-lb1`… (key-based only) |
| cluster | from vm-devops: `kubectl ...` (kubeconfig in `~/.kube/config`) |
| website | `https://<router school IP>/` (self-signed certificate) |
| Keycloak admin | `https://<router school IP>/auth/admin` (user `admin`, password in the vault) |
| HAProxy stats | from vm-devops: `curl http://10.10.0.11:8404/stats` |

Run long operations inside **tmux** on vm-devops (`tmux new -s work`, re-attach with
`tmux attach -t work`): they keep running if the SSH connection drops.

### Hardening in place
- SSH: key-based login only, no root login (role `common`; vm-devops excluded until
  `harden_ssh_on_devops: true`).
- Automation account `gymflow`: passwordless sudo, reachable only with the vm-devops SSH key.
- Secrets encrypted with **Ansible Vault**; database passwords are random and injected into
  Kubernetes as Secrets, never written in the repository.
- Each service has its own database user and can only access its own database.
- HAProxy config validated (`haproxy -c`) and SSH config validated (`sshd -t`) before being applied.
- The self-hosted runner only runs the deployment job of `cd.yml` (push to `main`),
  never code from Pull Requests (public repository).

---

## 6. Secrets (Ansible Vault)

`group_vars/all/vault.yml` exists **only on vm-devops**, encrypted. Its password is in
`~/.vault_pass` (mode 600). Edit it with `EDITOR=nano ansible-vault edit group_vars/all/vault.yml`.

| Variable | Used by |
|---|---|
| `vault_vcenter_user`, `vault_vcenter_password` | `provision.yml` (vCenter API) |
| `vault_template_password` | `provision.yml` (login inside new VMs through VMware Tools) |
| `vault_db_passwords` (one per database) | role `postgres` + Kubernetes Secrets `<service>-db` |
| `vault_keycloak_admin_password` | Keycloak admin account |
| `vault_keepalived_pass` | authentication between the two Keepalived (8 characters max) |
| `vault_runner_token` | one-time registration of the GitHub runner (expires after 1 hour) |

No registry token is needed: the images on GHCR are **public**, and the CD pushes them with
the automatic `GITHUB_TOKEN` of each workflow run.

---

## 7. Rebuilding the infrastructure from scratch

### 7.1 Template (once, by hand)
1. Create a VM from the Ubuntu Server 26.04 ISO on network `LAN` (OpenSSH server, user `gymflow`).
2. Inside: `apt full-upgrade`, `open-vm-tools`, `/etc/sudoers.d/gymflow` with
   `gymflow ALL=(ALL) NOPASSWD:ALL` (check with `visudo -c`).
3. Generalize: `cloud-init clean --logs`, remove `/etc/ssh/ssh_host_*`, empty `/etc/machine-id`,
   `poweroff`. Do not power it on again.
4. vSphere: *Template > Convert to template*.

### 7.2 Private network and router (once, by hand)
1. esx4 > Configure > Virtual switches > *Add networking*: new standard switch, **no physical
   adapter**, port group `LAN GymFlow`.
2. Clone `vm-router` (1 vCPU / 1 GB) with NIC 1 on `LAN` and NIC 2 on `LAN GymFlow`.
3. In its console: `ssh-keygen -A`, hostname, netplan, `ip_forward`, nftables (section 5).

### 7.3 vm-devops (once, by hand)
1. Clone `vm-devops` on `LAN GymFlow`, set `10.10.0.5/24`, gateway `10.10.0.1`,
   DNS `172.31.251.249` in `/etc/netplan/60-gymflow.yaml`, `ssh-keygen -A`, hostname.
2. ```bash
   sudo apt install -y git ansible python3-pyvmomi tmux
   ssh-keygen -t ed25519 -C "ansible@vm-devops" -N "" -f ~/.ssh/id_ed25519
   git clone https://github.com/<owner>/GymFlow.git && cd GymFlow/infra/ansible
   cp group_vars/all/vault.yml.example group_vars/all/vault.yml   # then fill it in
   echo '<vault password>' > ~/.vault_pass && chmod 600 ~/.vault_pass
   ansible-vault encrypt group_vars/all/vault.yml
   ```

### 7.4 Everything else (automated)
```bash
ansible-playbook provision.yml                    # create the 6 VMs (clone + bootstrap)
ansible all -m ping                               # every VM answers
ansible-playbook site.yml --tags common           # baseline on every VM
ansible-playbook site.yml --tags postgres         # database server
ansible-playbook site.yml --tags devops,k3s       # admin tools + K3s cluster
ansible-playbook site.yml --tags lb               # HAProxy + Keepalived
ansible-playbook site.yml --tags platform         # Kong, Kafka, Keycloak, secrets
ansible-playbook site.yml --tags runner           # GitHub runner (fresh token in the vault first)
```
Every command is **idempotent**: running it again only changes what differs from the
expected state. `--check --diff` shows what would change without changing anything.

Then push to `main`: the CD builds and deploys every microservice.

---

## 8. CI/CD

| | CI (`ci.yml`) | CD (`cd.yml`) |
|---|---|---|
| Trigger | every Pull Request to `main` | every push to `main` |
| Runs on | GitHub-hosted runners | build: GitHub runners · deploy: self-hosted runner on vm-devops |
| Steps | per service: Java 21, `./mvnw verify` against a throwaway PostgreSQL, `docker build` | build + push `ghcr.io/<owner>/gymflow-<service>:<commit sha>` and `:latest`, then `kubectl apply` of `k8s/apps/*.yaml` with `__OWNER__`/`__TAG__` replaced, then wait for every rollout |
| Result | completed/failed on the Pull Request | new version running in K3s |

Repository settings to keep:
- *Settings > Actions > General*: approval required for workflows from external contributors,
  workflow permissions **read** by default.
- *Settings > Branches*: protect `main` (Pull Request, 1 review, CI green before merging).

---

## 9. Deploying a microservice (contract for the developers)

A service can be deployed if it:
1. has a **Dockerfile** at the root of its folder (Spring Boot: copy `infra/templates/`);
2. listens on port **8080**;
3. exposes a health endpoint answering 200 **without authentication**
   (`/actuator/health/liveness` and `/readiness` for Spring Boot; with Spring Security, permit
   `/actuator/health/**`);
4. reads its configuration from **environment variables**.

Provided automatically to every service (ConfigMap `gymflow-common` + Secret `<service>-db`):
`SPRING_DATASOURCE_URL/USERNAME/PASSWORD`, `SPRING_KAFKA_BOOTSTRAP_SERVERS=kafka:9092`,
`SPRING_SECURITY_OAUTH2_RESOURCESERVER_JWT_JWK_SET_URI` (Keycloak public keys),
`KEYCLOAK_INTERNAL_URL`.

- Public URL: `https://<router school IP>/api/<service>/...` (Kong removes `/api/<service>`).
- Call between services inside the cluster: `http://<service>:8080/...`.
- New service: add its folder, copy `k8s/apps/_template.yaml` to `<service>.yaml` (replace
  `SERVICE`), add a database in `vars.yml` + vault, and add its name to the `matrix` of
  `ci.yml` and `cd.yml` and to the rollout loop of `cd.yml`.

---

## 10. Checks and demo

| Check | Command (from vm-devops) | Expected |
|---|---|---|
| Ansible reaches every VM | `ansible all -m ping` | 7 × SUCCESS |
| Cluster | `kubectl get nodes -o wide` | 3 nodes Ready |
| Databases | `ansible vm-db -b --become-user postgres -a "psql -c '\l'"` | 6 `<service>_db` |
| Platform + services | `kubectl -n kong get pods` · `kubectl -n gymflow get pods -o wide` | all Running (topic job Completed) |
| Kafka topic | `kubectl -n gymflow exec kafka-0 -- /opt/kafka/bin/kafka-topics.sh --bootstrap-server localhost:9092 --list` | `gymflow.inscriptions` |
| Website | `curl -k -I https://10.10.0.10/auth/` | 302 to the public Keycloak URL |
| Service health | `curl -k https://10.10.0.10/api/qrcode/actuator/health` | status UP |
| Protected endpoint | `curl -k -o /dev/null -w "%{http_code}" https://10.10.0.10/api/utilisateur/test` | 401 |

**Demo 1 – load balancer fail-over**
```bash
ssh vm-lb1 'sudo systemctl stop haproxy'; sleep 5
ssh vm-lb2 'ip -br a | grep ens160'          # VIP 10.10.0.10 is now on vm-lb2
curl -k -I https://10.10.0.10/auth/          # the site still answers
ssh vm-lb1 'sudo systemctl start haproxy'    # the VIP goes back to vm-lb1
```

**Demo 2 – autoscaling of qrcode (3 to 6 replicas above 60% CPU)**
```bash
kubectl -n gymflow get hpa -w                # in one terminal
# in another terminal: generate load on https://10.10.0.10/api/qrcode/...
```

---

## 11. Troubleshooting (lessons learned)

| Symptom | Cause | Fix |
|---|---|---|
| Cannot reach the router / site | its school IP comes from DHCP and changed | read it in vSphere (vm-router > Summary), update `public_host` in `vars.yml`, re-run `--tags platform` |
| SSH `Connection reset` / `refused` on a fresh clone | SSH host keys removed in the template | `sudo ssh-keygen -A && sudo systemctl restart ssh.socket ssh` (done by `bootstrap.sh`) |
| SSH session cut after `netplan apply` | network interfaces restarted | reconnect; prefer `netplan generate` to validate, keep the vSphere console as fallback |
| `the role 'xxx' was not found` | folder name case (Windows ignores it, Linux does not) | `git mv` through a temporary name; keep every file name lowercase |
| `Multiple virtual machines with same name` | VM names are not unique in the shared vCenter | always target VMs by **folder** (done in `provision.yml`) |
| `'NoneType' object has no attribute 'name'` in `provision.yml` | a clone was still running in vCenter | wait for *Recent tasks* to finish, then re-run |
| `vault password file was not found` | `~/.vault_pass` missing | create it (section 7.3) |
| Pod `0/1` restarting, probe returns 401 | Spring Security protects `/actuator/health` | permit `/actuator/health/**` in the service's `SecurityFilterChain` |
| Pod `ImagePullBackOff` | image private or wrong name | make the GHCR package public, check `ghcr.io/<owner>/gymflow-<service>` |
| Pod `CrashLoopBackOff` | application error, often database access | `kubectl -n gymflow logs deploy/<service>` |
| VIP does not move | Keepalived peers cannot talk | `journalctl -u keepalived` on both load balancers |

---

## 12. Known limitations and next steps

- **Single K3s master**: running pods survive its loss, but no deployment is possible until it is
  back (production would use 3 masters).
- **Self-signed certificate** on HAProxy (browser warning).
- **vm-router and vm-devops** are configured by hand: an Ansible `router` role would complete
  the "everything as code" approach.
- **Kong JWT plugin** prepared (`k8s/platform/kong-plugins.yaml`), to be finished with the
  Keycloak realm.
- **Per-VM firewall** (ufw) not enabled; the router firewall is the only filter.
- **Cloud version (v2)**: Dockerfiles, GHCR images, Kubernetes manifests and CI are reused as-is;
  router/HAProxy/Keepalived become a managed load balancer, K3s a managed Kubernetes,
  vm-db a managed PostgreSQL, `provision.yml` is replaced by Terraform, the vault by the cloud
  secret manager, and the self-hosted runner by GitHub runners with OIDC (no stored keys).
