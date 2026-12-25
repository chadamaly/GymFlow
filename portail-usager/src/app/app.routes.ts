import { Routes } from '@angular/router';
import { authGuard } from './auth/auth.guard';
import { HomePage } from './pages/home.page';
import { DashboardPage } from './pages/dashboard.page';
import { AuthCallbackPage } from './pages/auth-callback.page';
export const routes: Routes = [
  { path: '', component: HomePage },
  { path: 'auth/callback', component: AuthCallbackPage },
  { path: 'dashboard', component: DashboardPage, canActivate: [authGuard] },
  { path: '**', redirectTo: '' },
];
