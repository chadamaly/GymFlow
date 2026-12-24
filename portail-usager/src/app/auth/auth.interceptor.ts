import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { environment } from '../../environments/environment';
import { AuthService } from './auth.service';
export const authInterceptor: HttpInterceptorFn = (request, next) => {
  const token = inject(AuthService).accessToken();
  const apiRoot = environment.apiUrl;
  const isBffRequest = request.url === apiRoot || request.url.startsWith(`${apiRoot}/`) || request.url.startsWith(`${location.origin}${apiRoot}/`);
  return isBffRequest && token
    ? next(request.clone({ setHeaders: { Authorization: `Bearer ${token}` } }))
    : next(request);
};
