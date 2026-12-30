import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { filter, firstValueFrom } from 'rxjs';
import { AuthService } from '../../core/auth/auth.service';
import { InventoryApi } from '../../core/inventory-api.service';
import { errorMessage } from '../../core/format';
import { Modal } from '../../shared/modal';

@Component({
  selector: 'app-admin-layout',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, FormsModule, Modal],
  templateUrl: './admin-layout.html',
})
export class AdminLayout {
  protected readonly auth = inject(AuthService);
  private readonly api = inject(InventoryApi);
  private readonly router = inject(Router);
  protected readonly unread = signal(0);
  protected readonly showPassword = signal(false);
  protected readonly currentPassword = signal('');
  protected readonly newPassword = signal('');
  protected readonly passwordMessage = signal<string | null>(null);
  protected readonly passwordError = signal<string | null>(null);
  protected readonly savingPassword = signal(false);

  constructor() {
    this.refreshUnread();
    this.router.events.pipe(filter((event) => event instanceof NavigationEnd)).subscribe(() => this.refreshUnread());
  }

  protected logout(): void {
    this.auth.logout();
  }

  private refreshUnread(): void {
    this.api.unreadCount().subscribe({
      next: (result) => this.unread.set(result.unread),
      error: () => this.unread.set(0),
    });
  }

  protected async changePassword(): Promise<void> {
    this.passwordMessage.set(null);
    this.passwordError.set(null);
    this.savingPassword.set(true);
    try {
      await firstValueFrom(this.auth.changePassword(this.currentPassword(), this.newPassword()));
      this.currentPassword.set('');
      this.newPassword.set('');
      this.passwordMessage.set('Password updated.');
    } catch (err) {
      this.passwordError.set(errorMessage(err, 'Could not update the password.'));
    } finally {
      this.savingPassword.set(false);
    }
  }
}
