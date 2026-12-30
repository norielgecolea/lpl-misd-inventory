import { Component, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { AuthService } from '../../core/auth/auth.service';
import { InventoryApi } from '../../core/inventory-api.service';
import { errorMessage, formatWhen } from '../../core/format';
import { AppNotification } from '../../core/models';

@Component({
  selector: 'app-notifications',
  imports: [RouterLink],
  template: `
    <div class="page-head">
      <div>
        <h1>Notifications</h1>
        <p class="meta">End-of-life and warranty alerts for campus hardware.</p>
      </div>
      <div class="page-actions">
        @if (auth.isAdmin()) {
          <button class="btn-plain" type="button" (click)="scan()">Scan now</button>
        }
        <button class="btn" type="button" (click)="markAll()">Mark all read</button>
      </div>
    </div>
    @if (message()) { <p class="notice-ok">{{ message() }}</p> }
    @if (error()) { <p class="notice">{{ error() }}</p> }
    <div class="sheet">
      <table class="data">
        <thead><tr><th>When</th><th>Alert</th><th>Asset</th><th></th></tr></thead>
        <tbody>
          @for (row of notices(); track row.id) {
            <tr>
              <td>{{ formatWhen(row.createdAt) }}</td>
              <td>
                <strong>{{ row.title }}</strong>
                <div class="meta">{{ row.body }}</div>
              </td>
              <td>
                @if (row.assetId) {
                  <a [routerLink]="['/assets', row.assetId]">{{ row.assetTag }}</a>
                } @else {
                  —
                }
              </td>
              <td>
                @if (!row.readAt) {
                  <span class="pill" data-tone="warn">Unread</span>
                  <button class="linkish" style="margin-left: 10px" type="button" (click)="markRead(row)">Mark read</button>
                } @else {
                  <span class="pill" data-tone="ok">Read</span>
                }
              </td>
            </tr>
          } @empty {
            <tr><td colspan="4">No notifications.</td></tr>
          }
        </tbody>
      </table>
    </div>
  `,
})
export class NotificationsPage {
  protected readonly notices = signal<AppNotification[]>([]);
  protected readonly error = signal<string | null>(null);
  protected readonly message = signal<string | null>(null);
  protected readonly formatWhen = formatWhen;
  protected readonly auth = inject(AuthService);
  private readonly api = inject(InventoryApi);

  constructor() {
    void this.load();
  }

  protected async markRead(row: AppNotification): Promise<void> {
    await firstValueFrom(this.api.markNotificationRead(row.id));
    await this.load();
  }

  protected async markAll(): Promise<void> {
    await firstValueFrom(this.api.markAllNotificationsRead());
    this.message.set('All notifications marked read.');
    await this.load();
  }

  protected async scan(): Promise<void> {
    this.error.set(null);
    try {
      const result = await firstValueFrom(this.api.scanNotifications());
      this.message.set(`Scan created ${result.created} alerts.`);
      await this.load();
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not scan for lifecycle alerts.'));
    }
  }

  private async load(): Promise<void> {
    try {
      this.notices.set(await firstValueFrom(this.api.notifications()));
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not load notifications.'));
    }
  }
}
