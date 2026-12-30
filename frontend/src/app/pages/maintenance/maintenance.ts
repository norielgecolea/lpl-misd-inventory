import { Component, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { InventoryApi } from '../../core/inventory-api.service';
import { errorMessage, formatWhen, statusLabel, statusTone } from '../../core/format';
import { MaintenanceRecord } from '../../core/models';

@Component({
  selector: 'app-maintenance',
  imports: [RouterLink],
  template: `
    <div class="page-head">
      <div>
        <h1>Maintenance</h1>
        <p class="meta">Open and completed repair work on campus hardware.</p>
      </div>
    </div>
    @if (message()) { <p class="notice-ok">{{ message() }}</p> }
    @if (error()) { <p class="notice">{{ error() }}</p> }
    <div class="sheet">
      <table class="data">
        <thead><tr><th>Asset</th><th>Kind</th><th>Summary</th><th>Opened</th><th>Status</th><th></th></tr></thead>
        <tbody>
          @for (row of records(); track row.id) {
            <tr>
              <td><a [routerLink]="['/assets', row.assetId]">{{ row.assetTag }}</a></td>
              <td>{{ row.kind }}</td>
              <td>{{ row.summary }}</td>
              <td>{{ formatWhen(row.openedAt) }}</td>
              <td><span class="pill" [attr.data-tone]="statusTone(row.status)">{{ statusLabel(row.status) }}</span></td>
              <td>
                @if (row.status !== 'COMPLETED') {
                  <button class="linkish" type="button" (click)="complete(row)">Complete</button>
                }
              </td>
            </tr>
          } @empty {
            <tr><td colspan="6">No maintenance records.</td></tr>
          }
        </tbody>
      </table>
    </div>
  `,
})
export class MaintenancePage {
  protected readonly records = signal<MaintenanceRecord[]>([]);
  protected readonly error = signal<string | null>(null);
  protected readonly message = signal<string | null>(null);
  protected readonly formatWhen = formatWhen;
  protected readonly statusLabel = statusLabel;
  protected readonly statusTone = statusTone;
  private readonly api = inject(InventoryApi);

  constructor() {
    void this.load();
  }

  protected async complete(record: MaintenanceRecord): Promise<void> {
    this.error.set(null);
    try {
      await firstValueFrom(this.api.updateMaintenance(record.id, { status: 'COMPLETED' }));
      this.message.set('Maintenance completed.');
      await this.load();
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not complete maintenance.'));
    }
  }

  private async load(): Promise<void> {
    try {
      this.records.set(await firstValueFrom(this.api.maintenance()));
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not load maintenance.'));
    }
  }
}
