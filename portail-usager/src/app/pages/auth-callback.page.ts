import { Component, inject, OnInit } from '@angular/core';
import { Router } from '@angular/router';
import { AuthService } from '../auth/auth.service';
@Component({ standalone: true, template: '<div class="callback"><span class="spinner"></span><p>Connexion sécurisée en cours…</p></div>' })
export class AuthCallbackPage implements OnInit {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  async ngOnInit(): Promise<void> {
    try { await this.auth.completeLogin(); await this.router.navigateByUrl('/dashboard'); }
    catch { this.auth.clear(); await this.router.navigateByUrl('/?connexion=erreur'); }
  }
}
