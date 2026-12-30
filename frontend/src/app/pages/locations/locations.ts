import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { InventoryApi } from '../../core/inventory-api.service';
import { errorMessage } from '../../core/format';
import { Location } from '../../core/models';
import { Modal } from '../../shared/modal';

@Component({
  selector: 'app-locations',
  imports: [FormsModule, Modal],
  template: `
    <div class="page-head">
      <div>
        <h1>Locations</h1>
        <p class="meta">Buildings and rooms used when registering assets.</p>
      </div>
      <button class="btn" type="button" (click)="openCreate()">Add location</button>
    </div>
    @if (message()) { <p class="notice-ok">{{ message() }}</p> }
    @if (error() && !showForm()) { <p class="notice">{{ error() }}</p> }
    <div class="sheet">
      <table class="data">
        <thead><tr><th>Building</th><th>Room</th><th>Notes</th><th>Status</th><th></th></tr></thead>
        <tbody>
          @for (location of locations(); track location.id) {
            <tr>
              <td>{{ location.building }}</td>
              <td>{{ location.room }}</td>
              <td>{{ location.notes || '—' }}</td>
              <td><span class="pill" [attr.data-tone]="location.active ? 'ok' : 'bad'">{{ location.active ? 'Active' : 'Inactive' }}</span></td>
              <td><button class="linkish" type="button" (click)="openEdit(location)">Edit</button></td>
            </tr>
          } @empty {
            <tr><td colspan="5">No locations recorded.</td></tr>
          }
        </tbody>
      </table>
    </div>
    <app-modal [open]="showForm()" [title]="editingId() ? 'Edit location' : 'Add location'" (closed)="showForm.set(false)">
      @if (error()) { <p class="notice">{{ error() }}</p> }
      <form class="form-grid" (ngSubmit)="save()">
        <label class="lbl">Building<input class="field" name="building" [ngModel]="building()" (ngModelChange)="building.set($event)" /></label>
        <label class="lbl">Room<input class="field" name="room" [ngModel]="room()" (ngModelChange)="room.set($event)" /></label>
        <label class="lbl span-2">Notes<input class="field" name="notes" [ngModel]="notes()" (ngModelChange)="notes.set($event)" /></label>
        <label class="check span-2"><input type="checkbox" [checked]="active()" (change)="active.set($any($event.target).checked)" /> Active</label>
        <div class="form-actions">
          <button class="btn-plain" type="button" (click)="showForm.set(false)">Cancel</button>
          <button class="btn" type="submit">Save</button>
        </div>
      </form>
    </app-modal>
  `,
})
export class LocationsPage {
  protected readonly locations = signal<Location[]>([]);
  protected readonly showForm = signal(false);
  protected readonly editingId = signal<string | null>(null);
  protected readonly building = signal('');
  protected readonly room = signal('');
  protected readonly notes = signal('');
  protected readonly active = signal(true);
  protected readonly error = signal<string | null>(null);
  protected readonly message = signal<string | null>(null);
  private readonly api = inject(InventoryApi);

  constructor() {
    void this.load();
  }

  protected openCreate(): void {
    this.editingId.set(null);
    this.building.set('');
    this.room.set('');
    this.notes.set('');
    this.active.set(true);
    this.showForm.set(true);
  }

  protected openEdit(location: Location): void {
    this.editingId.set(location.id);
    this.building.set(location.building);
    this.room.set(location.room);
    this.notes.set(location.notes ?? '');
    this.active.set(location.active);
    this.showForm.set(true);
  }

  protected async save(): Promise<void> {
    this.error.set(null);
    const body = { building: this.building().trim(), room: this.room().trim(), notes: this.notes().trim() || null, active: this.active() };
    try {
      const id = this.editingId();
      if (id) {
        await firstValueFrom(this.api.updateLocation(id, body));
      } else {
        await firstValueFrom(this.api.createLocation(body));
      }
      this.showForm.set(false);
      this.message.set('Location saved.');
      await this.load();
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not save the location.'));
    }
  }

  private async load(): Promise<void> {
    try {
      this.locations.set(await firstValueFrom(this.api.locations()));
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not load locations.'));
    }
  }
}
