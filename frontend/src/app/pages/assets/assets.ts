import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { InventoryApi } from '../../core/inventory-api.service';
import { ASSET_CATEGORIES, ASSET_GROUPS, categoryLabel, errorMessage, formatDate, groupLabel, statusLabel } from '../../core/format';
import { Asset, Department, Location } from '../../core/models';
import { Modal } from '../../shared/modal';

@Component({
  selector: 'app-assets',
  imports: [FormsModule, RouterLink, Modal],
  templateUrl: './assets.html',
})
export class Assets {
  protected readonly assets = signal<Asset[]>([]);
  protected readonly departments = signal<Department[]>([]);
  protected readonly locations = signal<Location[]>([]);
  protected readonly categories = ASSET_CATEGORIES;
  protected readonly groups = ASSET_GROUPS;
  protected readonly categoryLabel = categoryLabel;
  protected readonly groupLabel = groupLabel;
  protected readonly statusLabel = statusLabel;
  protected readonly formatDate = formatDate;
  protected readonly query = signal('');
  protected readonly departmentId = signal('');
  protected readonly locationId = signal('');
  protected readonly category = signal('');
  protected readonly assetGroup = signal('');
  protected readonly status = signal('');
  protected readonly assigned = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly message = signal<string | null>(null);
  protected readonly showForm = signal(false);
  protected readonly saving = signal(false);

  protected readonly assetTag = signal('');
  protected readonly description = signal('');
  protected readonly formCategory = signal('COMPUTER');
  protected readonly formDepartment = signal('');
  protected readonly formLocation = signal('');
  protected readonly formStatus = signal('IN_SERVICE');
  protected readonly brand = signal('');
  protected readonly model = signal('');
  protected readonly serialNumber = signal('');
  protected readonly acquiredOn = signal('');
  protected readonly vendor = signal('');
  protected readonly purchaseOrder = signal('');
  protected readonly warrantyEnd = signal('');
  protected readonly formFactor = signal('DESKTOP');
  protected readonly processor = signal('');
  protected readonly memory = signal('');
  protected readonly operatingSystem = signal('');
  protected readonly includesMouse = signal(false);
  protected readonly includesKeyboard = signal(false);
  protected readonly includesMonitor = signal(false);

  private readonly api = inject(InventoryApi);

  constructor() {
    this.api.departments().subscribe({
      next: (departments) => this.departments.set(departments),
      error: (err) => this.error.set(errorMessage(err, 'Could not load departments.')),
    });
    this.api.locations().subscribe({
      next: (locations) => this.locations.set(locations.filter((location) => location.active)),
      error: () => undefined,
    });
    void this.load();
  }

  protected async load(): Promise<void> {
    this.error.set(null);
    try {
      const page = await firstValueFrom(
        this.api.assets({
          q: this.query().trim(),
          departmentId: this.departmentId(),
          locationId: this.locationId(),
          category: this.category(),
          assetGroup: this.assetGroup(),
          status: this.status(),
          assigned: this.assigned(),
        }),
      );
      this.assets.set(page.records);
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not load assets.'));
    }
  }

  protected async create(): Promise<void> {
    this.error.set(null);
    this.message.set(null);
    this.saving.set(true);
    const body: Record<string, unknown> = {
      assetTag: this.assetTag().trim(),
      category: this.formCategory(),
      description: this.description().trim(),
      departmentId: this.formDepartment(),
      locationId: this.formLocation() || null,
      status: this.formStatus(),
      brand: this.brand().trim() || null,
      model: this.model().trim() || null,
      serialNumber: this.serialNumber().trim() || null,
      acquiredOn: this.acquiredOn() || null,
      vendor: this.vendor().trim() || null,
      purchaseOrder: this.purchaseOrder().trim() || null,
      warrantyEnd: this.warrantyEnd() || null,
    };
    const computer = this.formCategory() === 'COMPUTER';
    const allInOne = this.formFactor() === 'AIO';
    const includeMouse = computer && this.includesMouse();
    const includeKeyboard = computer && this.includesKeyboard();
    const includeMonitor = computer && !allInOne && this.includesMonitor();
    body['includeMouse'] = includeMouse;
    body['includeKeyboard'] = includeKeyboard;
    body['includeMonitor'] = includeMonitor;
    if (computer) {
      body['specification'] = {
        formFactor: this.formFactor(),
        processor: this.processor().trim() || null,
        memory: this.memory().trim() || null,
        operatingSystem: this.operatingSystem().trim() || null,
      };
    }
    const added = [
      includeMouse ? `${body['assetTag']}-M` : '',
      includeKeyboard ? `${body['assetTag']}-K` : '',
      includeMonitor ? `${body['assetTag']}-MON` : '',
    ].filter((tag) => tag);
    try {
      await firstValueFrom(this.api.createAsset(body));
      this.showForm.set(false);
      this.assetTag.set('');
      this.description.set('');
      this.acquiredOn.set('');
      this.formFactor.set('DESKTOP');
      this.processor.set('');
      this.memory.set('');
      this.operatingSystem.set('');
      this.includesMouse.set(false);
      this.includesKeyboard.set(false);
      this.includesMonitor.set(false);
      this.message.set(added.length ? `Asset registered. Also added ${added.join(', ')}.` : 'Asset registered.');
      await this.load();
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not register the asset.'));
    } finally {
      this.saving.set(false);
    }
  }

  protected onFormFactor(value: string): void {
    this.formFactor.set(value);
  }
}
