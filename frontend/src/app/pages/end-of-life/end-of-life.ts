import { Component, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { InventoryApi } from '../../core/inventory-api.service';
import { errorMessage, formatDate } from '../../core/format';
import { EndOfLifeAsset } from '../../core/models';

@Component({
  selector: 'app-end-of-life',
  imports: [RouterLink],
  template: `
    <div class="page-head">
      <div>
        <h1>End of life</h1>
        <p class="meta">Assets that reach the end of useful life within the next year, including those already past that date.</p>
      </div>
    </div>
    @if (error()) { <p class="notice">{{ error() }}</p> }
    <div class="sheet">
      <table class="data">
        <thead><tr><th>Asset tag</th><th>Description</th><th>Department</th><th>Purchased</th><th>End of life</th></tr></thead>
        <tbody>
          @for (asset of assets(); track asset.id) {
            <tr>
              <td><a [routerLink]="['/assets', asset.id]">{{ asset.assetTag }}</a></td>
              <td>{{ asset.description }}</td>
              <td>{{ asset.departmentName }}</td>
              <td>{{ formatDate(asset.acquiredOn) }}</td>
              <td>{{ formatDate(asset.endOfLife) }}{{ asset.past ? ' · Past' : '' }}</td>
            </tr>
          } @empty {
            <tr><td colspan="5">No assets are nearing end of life.</td></tr>
          }
        </tbody>
      </table>
    </div>
  `,
})
export class EndOfLifePage {
  protected readonly assets = signal<EndOfLifeAsset[]>([]);
  protected readonly error = signal<string | null>(null);
  protected readonly formatDate = formatDate;
  private readonly api = inject(InventoryApi);

  constructor() {
    this.api.dashboard().subscribe({
      next: (dashboard) => this.assets.set(dashboard.nearingEndOfLife),
      error: (err) => this.error.set(errorMessage(err, 'Could not load end-of-life assets.')),
    });
  }
}
