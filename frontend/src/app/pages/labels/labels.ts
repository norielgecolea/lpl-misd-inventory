import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { printBarcodeLabels } from '../../core/barcode';
import { InventoryApi } from '../../core/inventory-api.service';
import { categoryLabel, errorMessage, statusLabel, statusTone } from '../../core/format';
import { Asset } from '../../core/models';

@Component({
  selector: 'app-labels',
  imports: [FormsModule, RouterLink],
  template: `
    <div class="page-head">
      <div>
        <h1>Barcode labels</h1>
        <p class="meta">Print Code 128 labels from asset tags. Scan a printed label to open the asset.</p>
      </div>
      <button class="btn" type="button" [disabled]="!selected().length" (click)="printSelected()">Print selected</button>
    </div>
    @if (error()) { <p class="notice">{{ error() }}</p> }
    <form class="toolbar" (ngSubmit)="load()">
      <label class="lbl">Search
        <input class="field" name="query" [ngModel]="query()" (ngModelChange)="query.set($event)" placeholder="Tag, serial, or description" />
      </label>
      <button class="btn" type="submit">Filter</button>
      <button class="btn-plain" type="button" (click)="toggleAll()">{{ allSelected() ? 'Clear selection' : 'Select all' }}</button>
    </form>
    <div class="sheet">
      <table class="data">
        <thead>
          <tr>
            <th></th>
            <th>Tag</th>
            <th>Type</th>
            <th>Description</th>
            <th>Department</th>
            <th>Status</th>
          </tr>
        </thead>
        <tbody>
          @for (asset of assets(); track asset.id) {
            <tr>
              <td><input type="checkbox" [checked]="isSelected(asset.id)" (change)="toggle(asset.id)" /></td>
              <td><a [routerLink]="['/assets', asset.id]">{{ asset.assetTag }}</a></td>
              <td>{{ categoryLabel(asset.category) }}</td>
              <td>{{ asset.description }}</td>
              <td>{{ asset.departmentName }}</td>
              <td><span class="pill" [attr.data-tone]="statusTone(asset.status)">{{ statusLabel(asset.status) }}</span></td>
            </tr>
          } @empty {
            <tr><td colspan="6">No assets match this filter.</td></tr>
          }
        </tbody>
      </table>
    </div>
  `,
})
export class LabelsPage {
  protected readonly assets = signal<Asset[]>([]);
  protected readonly selected = signal<string[]>([]);
  protected readonly query = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly categoryLabel = categoryLabel;
  protected readonly statusLabel = statusLabel;
  protected readonly statusTone = statusTone;
  private readonly api = inject(InventoryApi);

  constructor() {
    void this.load();
  }

  protected isSelected(id: string): boolean {
    return this.selected().includes(id);
  }

  protected allSelected(): boolean {
    return this.assets().length > 0 && this.selected().length === this.assets().length;
  }

  protected toggle(id: string): void {
    this.selected.update((ids) => (ids.includes(id) ? ids.filter((item) => item !== id) : [...ids, id]));
  }

  protected toggleAll(): void {
    this.selected.set(this.allSelected() ? [] : this.assets().map((asset) => asset.id));
  }

  protected printSelected(): void {
    const labels = this.assets()
      .filter((asset) => this.selected().includes(asset.id))
      .map((asset) => ({
        assetTag: asset.assetTag,
        description: asset.description,
        departmentName: asset.departmentName,
      }));
    try {
      printBarcodeLabels(labels);
    } catch (err) {
      this.error.set(err instanceof Error ? err.message : 'Could not print labels.');
    }
  }

  protected async load(): Promise<void> {
    this.error.set(null);
    try {
      const page = await firstValueFrom(this.api.assets({ q: this.query().trim() }));
      this.assets.set(page.records);
      this.selected.set([]);
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not load assets.'));
    }
  }
}
