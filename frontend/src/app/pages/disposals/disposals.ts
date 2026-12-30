import { Component, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { AuthService } from '../../core/auth/auth.service';
import { InventoryApi } from '../../core/inventory-api.service';
import { errorMessage, formatWhen, statusLabel, statusTone } from '../../core/format';
import { DisposalRequest } from '../../core/models';

@Component({
  selector: 'app-disposals',
  imports: [RouterLink],
  template: `
    <div class="page-head">
      <div>
        <h1>Disposal</h1>
        <p class="meta">Requests to retire assets, with admin approval before disposal.</p>
      </div>
    </div>
    @if (message()) { <p class="notice-ok">{{ message() }}</p> }
    @if (error()) { <p class="notice">{{ error() }}</p> }
    <div class="sheet">
      <table class="data">
        <thead><tr><th>Asset</th><th>Reason</th><th>Method</th><th>Requested</th><th>Status</th><th></th></tr></thead>
        <tbody>
          @for (row of records(); track row.id) {
            <tr>
              <td><a [routerLink]="['/assets', row.assetId]">{{ row.assetTag }}</a></td>
              <td>{{ row.reason }}</td>
              <td>{{ row.method }}</td>
              <td>{{ formatWhen(row.requestedAt) }} · {{ row.requestedBy }}</td>
              <td><span class="pill" [attr.data-tone]="statusTone(row.status)">{{ statusLabel(row.status) }}</span></td>
              <td>
                @if (auth.isAdmin() && row.status === 'REQUESTED') {
                  <button class="linkish" type="button" (click)="approve(row)">Approve</button>
                  <button class="linkish" type="button" (click)="reject(row)">Reject</button>
                }
                @if (auth.isAdmin() && row.status === 'APPROVED') {
                  <button class="linkish" type="button" (click)="complete(row)">Complete</button>
                }
              </td>
            </tr>
          } @empty {
            <tr><td colspan="6">No disposal requests.</td></tr>
          }
        </tbody>
      </table>
    </div>
  `,
})
export class DisposalsPage {
  protected readonly records = signal<DisposalRequest[]>([]);
  protected readonly error = signal<string | null>(null);
  protected readonly message = signal<string | null>(null);
  protected readonly formatWhen = formatWhen;
  protected readonly statusLabel = statusLabel;
  protected readonly statusTone = statusTone;
  protected readonly auth = inject(AuthService);
  private readonly api = inject(InventoryApi);

  constructor() {
    void this.load();
  }

  protected async approve(row: DisposalRequest): Promise<void> {
    await this.run(() => firstValueFrom(this.api.approveDisposal(row.id)), 'Disposal approved.');
  }

  protected async reject(row: DisposalRequest): Promise<void> {
    await this.run(() => firstValueFrom(this.api.rejectDisposal(row.id)), 'Disposal rejected.');
  }

  protected async complete(row: DisposalRequest): Promise<void> {
    await this.run(() => firstValueFrom(this.api.completeDisposal(row.id)), 'Asset disposed. The record was kept.');
  }

  private async run(action: () => Promise<unknown>, message: string): Promise<void> {
    this.error.set(null);
    try {
      await action();
      this.message.set(message);
      await this.load();
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not update the disposal request.'));
    }
  }

  private async load(): Promise<void> {
    try {
      this.records.set(await firstValueFrom(this.api.disposals()));
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not load disposal requests.'));
    }
  }
}
