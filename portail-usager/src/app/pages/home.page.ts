import { Component, inject } from '@angular/core';
import { AuthService } from '../auth/auth.service';
@Component({ standalone: true, template: `
<section class="hero"><div class="hero-copy"><span class="eyebrow"><span class="live-dot"></span> LE SPORT, SIMPLIFIÉ</span>
<h1>Votre club.<br><em>Votre rythme.</em></h1><p class="hero-text">Tout votre univers fitness réuni au même endroit. Gérez votre profil, vos abonnements et vos séances en quelques clics.</p>
<div class="hero-actions"><button class="button button-accent" type="button" (click)="auth.login()">Se connecter <span>?</span></button><button class="button button-outline" type="button" (click)="auth.login(true)">Créer un compte</button></div>
<div class="trust"><span class="avatar-stack"><i>A</i><i>M</i><i>L</i></span><span>Rejoignez une communauté<br><b>qui bouge chaque jour</b></span></div></div>
<div class="hero-visual"><div class="visual-grid"></div><div class="orbit orbit-one"></div><div class="orbit orbit-two"></div><div class="visual-label label-top"><span>01 / MOVE</span><span>EST. 2025</span></div><div class="figure"><div class="figure-head"></div><div class="figure-body"></div><div class="figure-arm"></div><div class="figure-leg"></div></div><div class="visual-card"><span class="card-icon">?</span><span><b>En mouvement</b><small>La meilleure version de vous.</small></span></div><div class="visual-label label-bottom">FITNESS · WELLNESS · COMMUNITY</div></div>
</section><section class="feature-strip"><div><span class="feature-number">01</span><span><b>Votre espace personnel</b><small>Un profil à jour, en toute simplicité</small></span></div><div><span class="feature-number">02</span><span><b>Vos abonnements</b><small>Les formules pensées pour vous</small></span></div><div><span class="feature-number">03</span><span><b>Vos réservations</b><small>La prochaine séance vous attend</small></span></div></section>` })
export class HomePage { readonly auth = inject(AuthService); }

