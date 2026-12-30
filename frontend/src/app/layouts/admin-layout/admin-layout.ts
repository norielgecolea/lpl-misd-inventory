import { Component, HostListener, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { filter, firstValueFrom } from 'rxjs';
import { AuthService } from '../../core/auth/auth.service';
import { InventoryApi } from '../../core/inventory-api.service';
import { errorMessage } from '../../core/format';
import { BarcodeScan } from '../../shared/barcode-scan';
import { Modal } from '../../shared/modal';

@Component({
  selector: 'app-admin-layout',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, FormsModule, Modal, BarcodeScan],
  templateUrl: './admin-layout.html',
})
export class AdminLayout {
  protected readonly auth = inject(AuthService);
  private readonly api = inject(InventoryApi);
  private readonly router = inject(Router);
  protected readonly unread = signal(0);
  protected readonly scanCode = signal('');
  protected readonly scanMessage = signal<string | null>(null);
  protected readonly showCamera = signal(false);
  protected readonly showPassword = signal(false);
  private scanBuffer = '';
  private scanStarted = 0;
  private lastScanKey = 0;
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

  protected onCameraScan(code: string): void {
    this.showCamera.set(false);
    this.scanCode.set(code);
    void this.lookupScan();
  }

  protected async lookupScan(): Promise<void> {
    const code = this.scanCode().trim();
    this.scanMessage.set(null);
    if (!code) {
      return;
    }
    try {
      const asset = await firstValueFrom(this.api.lookupAsset(code));
      this.scanCode.set('');
      await this.router.navigate(['/assets', asset.id]);
    } catch (err) {
      this.scanMessage.set(errorMessage(err, 'No asset matches that barcode.'));
    }
  }

  @HostListener('document:keydown', ['$event'])
  protected onScannerKey(event: KeyboardEvent): void {
    const target = event.target as HTMLElement | null;
    if (target && (target.tagName === 'INPUT' || target.tagName === 'TEXTAREA' || target.tagName === 'SELECT')) {
      this.scanBuffer = '';
      return;
    }
    if (event.key === 'Enter') {
      const code = this.scanBuffer.trim();
      const burst = Date.now() - this.scanStarted;
      this.scanBuffer = '';
      if (code.length >= 3 && burst < 1200) {
        event.preventDefault();
        this.scanCode.set(code);
        void this.lookupScan();
      }
      return;
    }
    if (event.key.length !== 1 || event.ctrlKey || event.altKey || event.metaKey) {
      return;
    }
    const now = Date.now();
    if (!this.scanBuffer || now - this.lastScanKey > 60) {
      this.scanBuffer = event.key;
      this.scanStarted = now;
    } else {
      this.scanBuffer += event.key;
    }
    this.lastScanKey = now;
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
