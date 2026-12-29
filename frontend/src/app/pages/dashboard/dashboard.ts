import { Component, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Dashboard } from '../../core/models';
import { InventoryApi } from '../../core/inventory-api.service';
import { categoryLabel, errorMessage, formatDate } from '../../core/format';

@Component({
  selector: 'app-dashboard',
  imports: [RouterLink],
  templateUrl: './dashboard.html',
})
export class DashboardPage {
  protected readonly summary = signal<Dashboard | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly categoryLabel = categoryLabel;
  protected readonly formatDate = formatDate;
  private readonly api = inject(InventoryApi);

  constructor() {
    this.api.dashboard().subscribe({
      next: (summary) => this.summary.set(summary),
      error: (err) => this.error.set(errorMessage(err, 'Could not load the dashboard.')),
    });
  }
}
