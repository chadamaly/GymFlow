import { Component, inject } from '@angular/core';
import { Router, RouterLink, RouterOutlet } from '@angular/router';
import { AuthService } from './auth/auth.service';

@Component({ selector: 'app-root', imports: [RouterLink, RouterOutlet], templateUrl: './app.html', styleUrl: './app.css' })
export class App {
  readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  async connect(createAccount = false): Promise<void> { await this.auth.login(createAccount); }
  signOut(): void { this.auth.logout(); }
}


