import { Component, computed, inject, input } from '@angular/core';
import { DomSanitizer } from '@angular/platform-browser';
import { code128Svg } from '../core/barcode';

@Component({
  selector: 'app-barcode',
  template: `<div class="barcode" [innerHTML]="svg()"></div>`,
})
export class BarcodeView {
  readonly value = input.required<string>();
  private readonly sanitizer = inject(DomSanitizer);
  protected readonly svg = computed(() => this.sanitizer.bypassSecurityTrustHtml(code128Svg(this.value())));
}