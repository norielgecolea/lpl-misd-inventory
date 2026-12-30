import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { InventoryApi } from '../../core/inventory-api.service';
import { errorMessage, formatWhen, statusLabel, statusTone } from '../../core/format';
import { Asset, Department, Personnel, Recommendation } from '../../core/models';
import { Modal } from '../../shared/modal';

@Component({
  selector: 'app-recommendations',
  imports: [FormsModule, Modal],
  templateUrl: './recommendations.html',
})
export class Recommendations {
  protected readonly items = signal<Recommendation[]>([]);
  protected readonly departments = signal<Department[]>([]);
  protected readonly personnel = signal<Personnel[]>([]);
  protected readonly assets = signal<Asset[]>([]);
  protected readonly departmentId = signal('');
  protected readonly personnelId = signal('');
  protected readonly assetId = signal('');
  protected readonly purpose = signal('');
  protected readonly remarks = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly message = signal<string | null>(null);
  protected readonly formatWhen = formatWhen;
  protected readonly statusLabel = statusLabel;
  protected readonly statusTone = statusTone;
  protected readonly showCreate = signal(false);
  private readonly api = inject(InventoryApi);

  constructor() {
    this.api.departments().subscribe({ next: (rows) => this.departments.set(rows), error: () => undefined });
    this.api.personnel().subscribe({
      next: (page) => this.personnel.set(page.records.filter((person) => person.active && !person.deleted)),
      error: () => undefined,
    });
    this.api.assets({}).subscribe({ next: (page) => this.assets.set(page.records), error: () => undefined });
    void this.load();
  }

  protected async load(): Promise<void> {
    try {
      const page = await firstValueFrom(this.api.recommendations());
      this.items.set(page.records);
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not load recommendations.'));
    }
  }

  protected async create(): Promise<void> {
    this.error.set(null);
    this.message.set(null);
    try {
      const created = await firstValueFrom(
        this.api.createRecommendation({
          departmentId: this.departmentId(),
          personnelId: this.personnelId() || null,
          purpose: this.purpose().trim(),
          lines: [{ assetId: this.assetId(), remarks: this.remarks().trim() || null }],
        }),
      );
      this.purpose.set('');
      this.message.set(`${created.recommendationNo} saved as a draft.`);
      this.showCreate.set(false);
      await this.load();
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not create the recommendation.'));
    }
  }

  protected async issue(item: Recommendation): Promise<void> {
    this.error.set(null);
    try {
      await firstValueFrom(this.api.issueRecommendation(item.id));
      this.message.set(`${item.recommendationNo} issued.`);
      await this.load();
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not issue the recommendation.'));
    }
  }

  protected async download(item: Recommendation): Promise<void> {
    this.error.set(null);
    try {
      const blob = await firstValueFrom(this.api.recommendationPdf(item.id));
      const url = URL.createObjectURL(blob);
      const link = document.createElement('a');
      link.href = url;
      link.download = `${item.recommendationNo}.pdf`;
      link.click();
      URL.revokeObjectURL(url);
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not download the PDF.'));
    }
  }
}
