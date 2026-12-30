import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { InventoryApi } from '../../core/inventory-api.service';
import { errorMessage } from '../../core/format';

@Component({
  selector: 'app-notification-settings',
  imports: [FormsModule],
  template: `
    <div class="page-head">
      <div>
        <h1>Notification settings</h1>
        <p class="meta">Lead days used to raise end-of-life and warranty alerts.</p>
      </div>
    </div>
    @if (message()) { <p class="notice-ok">{{ message() }}</p> }
    @if (error()) { <p class="notice">{{ error() }}</p> }
    <form class="form-grid" (ngSubmit)="save()">
      <label class="lbl span-2">End-of-life lead days
        <input class="field" name="eolLeadDays" [ngModel]="eolLeadDays()" (ngModelChange)="eolLeadDays.set($event)" />
      </label>
      <label class="lbl span-2">Warranty lead days
        <input class="field" name="warrantyLeadDays" [ngModel]="warrantyLeadDays()" (ngModelChange)="warrantyLeadDays.set($event)" />
      </label>
      <p class="hint span-2">Comma-separated days before the date. Use 0 for the day itself and any later date.</p>
      <div class="form-actions">
        <button class="btn" type="submit">Save settings</button>
      </div>
    </form>
  `,
})
export class NotificationSettingsPage {
  protected readonly eolLeadDays = signal('180,90,30,0');
  protected readonly warrantyLeadDays = signal('90,30');
  protected readonly error = signal<string | null>(null);
  protected readonly message = signal<string | null>(null);
  private readonly api = inject(InventoryApi);

  constructor() {
    this.api.notificationSettings().subscribe({
      next: (settings) => {
        this.eolLeadDays.set(settings.eolLeadDays);
        this.warrantyLeadDays.set(settings.warrantyLeadDays);
      },
      error: (err) => this.error.set(errorMessage(err, 'Could not load notification settings.')),
    });
  }

  protected async save(): Promise<void> {
    this.error.set(null);
    try {
      await firstValueFrom(this.api.updateNotificationSettings({
        eolLeadDays: this.eolLeadDays(),
        warrantyLeadDays: this.warrantyLeadDays(),
      }));
      this.message.set('Notification settings saved.');
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not save notification settings.'));
    }
  }
}
