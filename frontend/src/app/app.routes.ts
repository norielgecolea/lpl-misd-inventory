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
      { path: 'dashboard', loadComponent: () => import('./pages/dashboard/dashboard').then((m) => m.DashboardPage) },
      { path: 'notifications', loadComponent: () => import('./pages/notifications/notifications').then((m) => m.NotificationsPage) },
      { path: 'assets', loadComponent: () => import('./pages/assets/assets').then((m) => m.Assets) },
      { path: 'assets/register', loadComponent: () => import('./pages/asset-register/asset-register').then((m) => m.AssetRegisterPage) },
      { path: 'labels', loadComponent: () => import('./pages/labels/labels').then((m) => m.LabelsPage) },
      { path: 'assets/:id', loadComponent: () => import('./pages/asset-detail/asset-detail').then((m) => m.AssetDetail) },
      { path: 'locations', loadComponent: () => import('./pages/locations/locations').then((m) => m.LocationsPage) },
      { path: 'asset-types', loadComponent: () => import('./pages/asset-types/asset-types').then((m) => m.AssetTypesPage) },
      { path: 'maintenance', loadComponent: () => import('./pages/maintenance/maintenance').then((m) => m.MaintenancePage) },
      { path: 'disposals', loadComponent: () => import('./pages/disposals/disposals').then((m) => m.DisposalsPage) },
      { path: 'end-of-life', loadComponent: () => import('./pages/end-of-life/end-of-life').then((m) => m.EndOfLifePage) },
      { path: 'personnel', loadComponent: () => import('./pages/personnel/personnel').then((m) => m.PersonnelPage) },
      { path: 'departments', loadComponent: () => import('./pages/departments/departments').then((m) => m.Departments) },
      { path: 'recommendations', loadComponent: () => import('./pages/recommendations/recommendations').then((m) => m.Recommendations) },
      { path: 'users', canActivate: [adminGuard], loadComponent: () => import('./pages/users/users').then((m) => m.Users) },
      { path: 'audit', canActivate: [adminGuard], loadComponent: () => import('./pages/audit/audit').then((m) => m.Audit) },
      {
        path: 'notification-settings',
        canActivate: [adminGuard],
        loadComponent: () => import('./pages/notification-settings/notification-settings').then((m) => m.NotificationSettingsPage),
      },
    ],
  },
  { path: '**', redirectTo: 'dashboard' },
];
