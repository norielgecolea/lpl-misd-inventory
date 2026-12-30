import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { AuthService } from '../../core/auth/auth.service';
import { InventoryApi } from '../../core/inventory-api.service';
import { ASSET_GROUPS, errorMessage, groupLabel } from '../../core/format';
import { AssetType } from '../../core/models';
import { Modal } from '../../shared/modal';

@Component({
  selector: 'app-asset-types',
  imports: [FormsModule, Modal],
  template: `
    <div class="page-head">
      <div>
        <h1>Asset types</h1>
        <p class="meta">Hardware categories, groups, and useful-life defaults.</p>
      </div>
      @if (auth.isAdmin()) {
        <button class="btn" type="button" (click)="openCreate()">Add type</button>
      }
    </div>
    @if (message()) { <p class="notice-ok">{{ message() }}</p> }
    @if (error() && !showForm()) { <p class="notice">{{ error() }}</p> }
    <div class="sheet">
      <table class="data">
        <thead><tr><th>Code</th><th>Name</th><th>Group</th><th>Useful life</th><th>Status</th><th></th></tr></thead>
        <tbody>
          @for (type of types(); track type.id) {
            <tr>
              <td>{{ type.code }}</td>
              <td>{{ type.name }}</td>
              <td>{{ groupLabel(type.assetGroup) }}</td>
              <td>{{ type.usefulLifeYears }} years</td>
              <td><span class="pill" [attr.data-tone]="type.active ? 'ok' : 'bad'">{{ type.active ? 'Active' : 'Inactive' }}</span></td>
              <td>
                @if (auth.isAdmin()) {
                  <button class="linkish" type="button" (click)="openEdit(type)">Edit</button>
                }
              </td>
            </tr>
          }
        </tbody>
      </table>
    </div>
    <app-modal [open]="showForm()" [title]="editingId() ? 'Edit asset type' : 'Add asset type'" (closed)="showForm.set(false)">
      @if (error()) { <p class="notice">{{ error() }}</p> }
      <form class="form-grid" (ngSubmit)="save()">
        <label class="lbl">Code<input class="field" name="code" [ngModel]="code()" (ngModelChange)="code.set($event)" /></label>
        <label class="lbl">Name<input class="field" name="name" [ngModel]="name()" (ngModelChange)="name.set($event)" /></label>
        <label class="lbl">Group
          <select class="field" name="assetGroup" [ngModel]="assetGroup()" (ngModelChange)="assetGroup.set($event)">
            @for (group of groups; track group) {
              <option [value]="group">{{ groupLabel(group) }}</option>
            }
          </select>
        </label>
        <label class="lbl">Useful life (years)<input class="field" name="usefulLifeYears" [ngModel]="usefulLifeYears()" (ngModelChange)="usefulLifeYears.set($event)" /></label>
        <label class="check"><input type="checkbox" [checked]="requiresComputerSpec()" (change)="requiresComputerSpec.set($any($event.target).checked)" /> Computer specifications</label>
        <label class="check"><input type="checkbox" [checked]="active()" (change)="active.set($any($event.target).checked)" /> Active</label>
        <div class="form-actions">
          <button class="btn-plain" type="button" (click)="showForm.set(false)">Cancel</button>
          <button class="btn" type="submit">Save</button>
        </div>
      </form>
    </app-modal>
  `,
})
export class AssetTypesPage {
  protected readonly types = signal<AssetType[]>([]);
  protected readonly groups = ASSET_GROUPS;
  protected readonly groupLabel = groupLabel;
  protected readonly showForm = signal(false);
  protected readonly editingId = signal<string | null>(null);
  protected readonly code = signal('');
  protected readonly name = signal('');
  protected readonly assetGroup = signal('OTHER');
  protected readonly usefulLifeYears = signal('5');
  protected readonly requiresComputerSpec = signal(false);
  protected readonly active = signal(true);
  protected readonly error = signal<string | null>(null);
  protected readonly message = signal<string | null>(null);
  protected readonly auth = inject(AuthService);
  private readonly api = inject(InventoryApi);

  constructor() {
    void this.load();
  }

  protected openCreate(): void {
    this.editingId.set(null);
    this.code.set('');
    this.name.set('');
    this.assetGroup.set('OTHER');
    this.usefulLifeYears.set('5');
    this.requiresComputerSpec.set(false);
    this.active.set(true);
    this.showForm.set(true);
  }

  protected openEdit(type: AssetType): void {
    this.editingId.set(type.id);
    this.code.set(type.code);
    this.name.set(type.name);
    this.assetGroup.set(type.assetGroup);
    this.usefulLifeYears.set(String(type.usefulLifeYears));
    this.requiresComputerSpec.set(type.requiresComputerSpec);
    this.active.set(type.active);
    this.showForm.set(true);
  }

  protected async save(): Promise<void> {
    this.error.set(null);
    const body = {
      code: this.code().trim(),
      name: this.name().trim(),
      assetGroup: this.assetGroup(),
      usefulLifeYears: Number(this.usefulLifeYears()),
      requiresComputerSpec: this.requiresComputerSpec(),
      active: this.active(),
    };
    try {
      const id = this.editingId();
      if (id) {
        await firstValueFrom(this.api.updateAssetType(id, body));
      } else {
        await firstValueFrom(this.api.createAssetType(body));
      }
      this.showForm.set(false);
      this.message.set('Asset type saved.');
      await this.load();
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not save the asset type.'));
    }
  }

  private async load(): Promise<void> {
    try {
      this.types.set(await firstValueFrom(this.api.assetTypes()));
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not load asset types.'));
    }
  }
}
