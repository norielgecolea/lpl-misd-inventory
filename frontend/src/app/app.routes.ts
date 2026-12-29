import { Routes } from '@angular/router';
import { adminGuard, authGuard, guestGuard } from './core/auth/auth.guards';

export const routes: Routes = [
  {
    path: '',
    loadComponent: () => import('./pages/login/login').then((m) => m.Login),
    canActivate: [guestGuard],
    pathMatch: 'full',
  },
  { path: 'login', redirectTo: '' },
  {
    path: '',
    loadComponent: () => import('./layouts/admin-layout/admin-layout').then((m) => m.AdminLayout),
    canActivate: [authGuard],
    children: [
      {
        path: 'dashboard',
        loadComponent: () => import('./pages/dashboard/dashboard').then((m) => m.DashboardPage),
      },
      {
        path: 'assets',
        loadComponent: () => import('./pages/assets/assets').then((m) => m.Assets),
      },
      {
        path: 'assets/:id',
        loadComponent: () => import('./pages/asset-detail/asset-detail').then((m) => m.AssetDetail),
      },
      {
        path: 'personnel',
        loadComponent: () => import('./pages/personnel/personnel').then((m) => m.PersonnelPage),
      },
      {
        path: 'departments',
        loadComponent: () => import('./pages/departments/departments').then((m) => m.Departments),
      },
      {
        path: 'recommendations',
        loadComponent: () => import('./pages/recommendations/recommendations').then((m) => m.Recommendations),
      },
      {
        path: 'users',
        canActivate: [adminGuard],
        loadComponent: () => import('./pages/users/users').then((m) => m.Users),
      },
      {
        path: 'audit',
        canActivate: [adminGuard],
        loadComponent: () => import('./pages/audit/audit').then((m) => m.Audit),
      },
    ],
  },
  { path: '**', redirectTo: 'dashboard' },
];
