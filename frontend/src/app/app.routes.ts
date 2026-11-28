import { Routes } from '@angular/router';
import { authGuard, roleGuard } from './core/auth.guard';
import { ShellComponent } from './shell.component';

export const routes: Routes = [
  { path: 'login', loadComponent: () => import('./features/login/login.component').then((m) => m.LoginComponent) },
  {
    path: '',
    component: ShellComponent,
    canActivate: [authGuard],
    children: [
      {
        path: '',
        title: 'Dashboard · GarageDesk',
        loadComponent: () => import('./features/dashboard/dashboard.component').then((m) => m.DashboardComponent),
      },
      {
        path: 'appointments',
        title: 'Appointments · GarageDesk',
        loadComponent: () =>
          import('./features/appointments/appointments.component').then((m) => m.AppointmentsComponent),
      },
      {
        path: 'customers',
        title: 'Customers · GarageDesk',
        loadComponent: () => import('./features/customers/customers.component').then((m) => m.CustomersComponent),
      },
      {
        path: 'invoices',
        title: 'Invoices · GarageDesk',
        canActivate: [roleGuard('ADMIN', 'RECEPTION')],
        loadComponent: () => import('./features/invoices/invoices.component').then((m) => m.InvoicesComponent),
      },
      {
        path: 'inventory',
        title: 'Inventory · GarageDesk',
        loadComponent: () => import('./features/inventory/inventory.component').then((m) => m.InventoryComponent),
      },
      {
        path: 'delivery-notes',
        title: 'Delivery notes · GarageDesk',
        canActivate: [roleGuard('ADMIN', 'RECEPTION')],
        loadComponent: () =>
          import('./features/delivery-notes/delivery-notes.component').then((m) => m.DeliveryNotesComponent),
      },
    ],
  },
  { path: '**', redirectTo: '' },
];
