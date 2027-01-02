import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { InventoryApi } from '../../core/inventory-api.service';
import { ASSET_CATEGORIES, ASSET_GROUPS, categoryLabel, errorMessage, formatDate, groupLabel, statusLabel, statusTone } from '../../core/format';
import { Asset, Department, Location } from '../../core/models';
import { Modal } from '../../shared/modal';
import { AssetRegisterForm } from '../asset-register/asset-register';

@Component({
  selector: 'app-assets',
  imports: [FormsModule, RouterLink, Modal, AssetRegisterForm],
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
  protected readonly statusTone = statusTone;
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
  protected readonly showRegister = signal(false);

  private readonly api = inject(InventoryApi);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);

  constructor() {
    this.api.departments().subscribe({
      next: (departments) => this.departments.set(departments),
      error: (err) => this.error.set(errorMessage(err, 'Could not load departments.')),
    });
    this.api.locations().subscribe({
      next: (locations) => this.locations.set(locations.filter((location) => location.active)),
      error: () => undefined,
    });
    if (this.route.snapshot.queryParamMap.get('register') === '1') {
      this.showRegister.set(true);
      void this.router.navigate([], { queryParams: {}, replaceUrl: true });
    }
    void this.load();
  }

  protected openRegister(): void {
    this.showRegister.set(true);
  }

  protected closeRegister(): void {
    this.showRegister.set(false);
  }

  protected async onRegistered(message: string): Promise<void> {
    this.showRegister.set(false);
    this.message.set(message);
    await this.load();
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
}
