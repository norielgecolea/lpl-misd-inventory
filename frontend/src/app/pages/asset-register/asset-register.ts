import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { printBarcodeLabels } from '../../core/barcode';
import { InventoryApi } from '../../core/inventory-api.service';
import { ASSET_CATEGORIES, categoryLabel, errorMessage } from '../../core/format';
import { Asset, Department, Location } from '../../core/models';
import { BarcodeScan } from '../../shared/barcode-scan';
import { Modal } from '../../shared/modal';

const LAST_PLACE_KEY = 'lpu_asset_last_place';

@Component({
  selector: 'app-asset-register',
  imports: [FormsModule, RouterLink, Modal, BarcodeScan],
  templateUrl: './asset-register.html',
})
export class AssetRegisterPage {
  protected readonly departments = signal<Department[]>([]);
  protected readonly locations = signal<Location[]>([]);
  protected readonly categories = ASSET_CATEGORIES;
  protected readonly categoryLabel = categoryLabel;
  protected readonly error = signal<string | null>(null);
  protected readonly message = signal<string | null>(null);
  protected readonly saving = signal(false);
  protected readonly created = signal<Asset[]>([]);
  protected readonly showCamera = signal(false);

  protected readonly assetTag = signal('');
  protected readonly description = signal('');
  protected readonly formCategory = signal('COMPUTER');
  protected readonly formDepartment = signal('');
  protected readonly formLocation = signal('');
  protected readonly formStatus = signal('IN_STOCK');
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
  protected readonly storage = signal('');
  protected readonly operatingSystem = signal('');
  protected readonly includesMouse = signal(true);
  protected readonly includesKeyboard = signal(true);
  protected readonly includesMonitor = signal(true);
  private descriptionIsAutomatic = true;

  private readonly api = inject(InventoryApi);
  private readonly router = inject(Router);

  constructor() {
    this.api.departments().subscribe({
      next: (departments) => {
        this.departments.set(departments);
        this.restorePlace();
      },
      error: (err) => this.error.set(errorMessage(err, 'Could not load departments.')),
    });
    this.api.locations().subscribe({
      next: (locations) => {
        this.locations.set(locations.filter((location) => location.active));
        this.restorePlace();
      },
      error: () => undefined,
    });
    void this.suggestTag();
    this.onCategory('COMPUTER');
  }

  protected setDescription(value: string): void {
    this.description.set(value);
    this.descriptionIsAutomatic = value.trim() === categoryLabel(this.formCategory());
  }

  protected onCategory(value: string): void {
    this.formCategory.set(value);
    if (this.descriptionIsAutomatic || !this.description().trim()) {
      this.description.set(categoryLabel(value));
      this.descriptionIsAutomatic = true;
    }
    const computer = value === 'COMPUTER';
    this.includesMouse.set(computer);
    this.includesKeyboard.set(computer);
    this.includesMonitor.set(computer && this.formFactor() !== 'AIO');
  }

  protected onFormFactor(value: string): void {
    this.formFactor.set(value);
    if (value === 'AIO') {
      this.includesMonitor.set(false);
    }
  }

  protected applySerial(code: string): void {
    this.serialNumber.set(code.trim());
    this.showCamera.set(false);
  }

  protected async create(andPrint: boolean): Promise<void> {
    this.error.set(null);
    this.message.set(null);
    if (!this.assetTag().trim() || !this.description().trim() || !this.formDepartment()) {
      this.error.set('Asset tag, description, and department are required.');
      return;
    }
    this.saving.set(true);
    const computer = this.formCategory() === 'COMPUTER';
    const allInOne = this.formFactor() === 'AIO';
    const includeMouse = computer && this.includesMouse();
    const includeKeyboard = computer && this.includesKeyboard();
    const includeMonitor = computer && !allInOne && this.includesMonitor();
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
      includeMouse,
      includeKeyboard,
      includeMonitor,
    };
    if (computer) {
      body['specification'] = {
        formFactor: this.formFactor(),
        processor: this.processor().trim() || null,
        memory: this.memory().trim() || null,
        storage: this.storage().trim() || null,
        operatingSystem: this.operatingSystem().trim() || null,
      };
    }
    try {
      const asset = await firstValueFrom(this.api.createAsset(body));
      localStorage.setItem(
        LAST_PLACE_KEY,
        JSON.stringify({ departmentId: this.formDepartment(), locationId: this.formLocation() }),
      );
      const extras = [
        includeMouse ? `${asset.assetTag}-M` : '',
        includeKeyboard ? `${asset.assetTag}-K` : '',
        includeMonitor ? `${asset.assetTag}-MON` : '',
      ].filter((tag) => tag);
      const labels = [
        { assetTag: asset.assetTag, description: asset.description, departmentName: asset.departmentName },
        ...extras.map((tag) => ({
          assetTag: tag,
          description: tag.endsWith('-M') ? 'Mouse' : tag.endsWith('-K') ? 'Keyboard' : 'Monitor',
          departmentName: asset.departmentName,
        })),
      ];
      this.created.set([asset]);
      this.message.set(
        extras.length ? `Asset registered. Also added ${extras.join(', ')}.` : 'Asset registered.',
      );
      if (andPrint) {
        printBarcodeLabels(labels);
      }
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not register the asset.'));
    } finally {
      this.saving.set(false);
    }
  }

  protected async registerAnother(): Promise<void> {
    this.created.set([]);
    this.message.set(null);
    this.serialNumber.set('');
    this.brand.set('');
    this.model.set('');
    this.processor.set('');
    this.memory.set('');
    this.storage.set('');
    this.operatingSystem.set('');
    this.description.set(categoryLabel(this.formCategory()));
    await this.suggestTag();
  }

  protected openCreated(): void {
    const asset = this.created()[0];
    if (asset) {
      void this.router.navigate(['/assets', asset.id]);
    }
  }

  private async suggestTag(): Promise<void> {
    try {
      const next = await firstValueFrom(this.api.nextAssetTag());
      this.assetTag.set(next.assetTag);
    } catch {
      this.assetTag.set('');
    }
  }

  private restorePlace(): void {
    const raw = localStorage.getItem(LAST_PLACE_KEY);
    if (!raw) {
      return;
    }
    try {
      const place = JSON.parse(raw) as { departmentId?: string; locationId?: string };
      if (place.departmentId && this.departments().some((department) => department.id === place.departmentId)) {
        this.formDepartment.set(place.departmentId);
      }
      if (place.locationId && this.locations().some((location) => location.id === place.locationId)) {
        this.formLocation.set(place.locationId);
      }
    } catch {
      localStorage.removeItem(LAST_PLACE_KEY);
    }
  }
}
