import { Injectable, signal } from '@angular/core';
import { environment } from '../../environments/environment';

type StoredAuth = { accessToken: string; idToken?: string; expiresAt: number };

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly storageKey = 'gymflow.auth';
  private readonly issuer = `${environment.keycloakUrl}/realms/${environment.realm}`;
  private readonly authState = signal<StoredAuth | null>(this.readStored());
  readonly isAuthenticated = this.authState.asReadonly();
  readonly accessToken = () => this.authState()?.accessToken ?? null;

  async completeLogin(): Promise<boolean> {
    const url = new URL(location.href);
    const code = url.searchParams.get('code');
    if (!code) return false;
    const expectedState = sessionStorage.getItem('gymflow.oidc.state');
    const state = url.searchParams.get('state');
    const verifier = sessionStorage.getItem('gymflow.oidc.verifier');
    sessionStorage.removeItem('gymflow.oidc.state');
    sessionStorage.removeItem('gymflow.oidc.verifier');
    if (!expectedState || state !== expectedState || !verifier) throw new Error('Réponse OIDC invalide.');

    const response = await fetch(`${this.issuer}/protocol/openid-connect/token`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
      body: new URLSearchParams({
        grant_type: 'authorization_code', client_id: environment.clientId, code,
        redirect_uri: `${location.origin}/auth/callback`, code_verifier: verifier,
      }),
    });
    if (!response.ok) throw new Error('La connexion Keycloak a échoué.');
    const token = await response.json() as { access_token: string; id_token?: string; expires_in: number };
    this.save({ accessToken: token.access_token, idToken: token.id_token, expiresAt: Date.now() + token.expires_in * 1000 });
    history.replaceState({}, '', '/dashboard');
    return true;
  }

  async login(createAccount = false): Promise<void> {
    const verifier = this.randomString(64);
    const state = this.randomString(32);
    sessionStorage.setItem('gymflow.oidc.verifier', verifier);
    sessionStorage.setItem('gymflow.oidc.state', state);
    const digest = await crypto.subtle.digest('SHA-256', new TextEncoder().encode(verifier));
    const challenge = this.base64Url(new Uint8Array(digest));
    const params = new URLSearchParams({
      client_id: environment.clientId, redirect_uri: `${location.origin}/auth/callback`,
      response_type: 'code', scope: 'openid profile email', code_challenge: challenge,
      code_challenge_method: 'S256', state,
    });
    if (createAccount) params.set('prompt', 'create');
    location.assign(`${this.issuer}/protocol/openid-connect/auth?${params}`);
  }

  logout(): void {
    const idToken = this.authState()?.idToken;
    this.clear();
    const params = new URLSearchParams({ client_id: environment.clientId, post_logout_redirect_uri: location.origin });
    if (idToken) params.set('id_token_hint', idToken);
    location.assign(`${this.issuer}/protocol/openid-connect/logout?${params}`);
  }

  clear(): void { sessionStorage.removeItem(this.storageKey); this.authState.set(null); }

  private save(value: StoredAuth): void { sessionStorage.setItem(this.storageKey, JSON.stringify(value)); this.authState.set(value); }
  private readStored(): StoredAuth | null {
    try {
      const value = JSON.parse(sessionStorage.getItem(this.storageKey) ?? 'null') as StoredAuth | null;
      if (value && value.expiresAt > Date.now()) return value;
    } catch { /* Invalid session data is discarded. */ }
    sessionStorage.removeItem(this.storageKey);
    return null;
  }
  private randomString(length: number): string {
    const bytes = crypto.getRandomValues(new Uint8Array(length));
    return this.base64Url(bytes);
  }
  private base64Url(bytes: Uint8Array): string {
    let binary = ''; bytes.forEach((value) => binary += String.fromCharCode(value));
    return btoa(binary).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
  }
}
