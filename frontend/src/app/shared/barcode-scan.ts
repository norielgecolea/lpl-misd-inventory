import { afterNextRender, Component, ElementRef, OnDestroy, output, signal, viewChild } from '@angular/core';

type BarcodeDetectorLike = {
  detect(source: ImageBitmapSource): Promise<Array<{ rawValue: string }>>;
};

@Component({
  selector: 'app-barcode-scan',
  template: `
    <div class="scan-panel">
      @if (error()) {
        <p class="notice">{{ error() }}</p>
      }
      <video #preview class="scan-video" autoplay playsinline muted></video>
      <p class="hint">Point the camera at the asset barcode, or use a USB barcode scanner in the scan box.</p>
      <div class="form-actions">
        <button class="btn-plain" type="button" (click)="stopped.emit()">Close camera</button>
      </div>
    </div>
  `,
})
export class BarcodeScan implements OnDestroy {
  readonly scanned = output<string>();
  readonly stopped = output<void>();
  protected readonly error = signal<string | null>(null);
  private readonly preview = viewChild<ElementRef<HTMLVideoElement>>('preview');
  private stream: MediaStream | null = null;
  private timer: number | null = null;
  private detector: BarcodeDetectorLike | null = null;
  private closed = false;

  constructor() {
    afterNextRender(() => void this.start());
  }

  ngOnDestroy(): void {
    this.stop();
  }

  private async start(): Promise<void> {
    const Detector = (window as Window & { BarcodeDetector?: new (options?: { formats: string[] }) => BarcodeDetectorLike })
      .BarcodeDetector;
    if (!Detector) {
      this.error.set('This browser cannot read barcodes with the camera. Use a USB barcode scanner, or Chrome or Edge.');
      return;
    }
    if (!navigator.mediaDevices?.getUserMedia) {
      this.error.set('Camera access is not available in this browser.');
      return;
    }
    try {
      this.detector = new Detector({
        formats: ['code_128', 'code_39', 'ean_13', 'ean_8', 'upc_a', 'upc_e', 'qr_code'],
      });
      this.stream = await navigator.mediaDevices.getUserMedia({ video: { facingMode: 'environment' } });
      const video = this.preview()?.nativeElement;
      if (!video) {
        return;
      }
      video.srcObject = this.stream;
      await video.play();
      this.timer = window.setInterval(() => void this.tick(video), 250);
    } catch {
      this.error.set('Could not open the camera. Allow camera access, or use a USB barcode scanner.');
    }
  }

  private async tick(video: HTMLVideoElement): Promise<void> {
    if (this.closed || !this.detector || video.readyState < 2) {
      return;
    }
    try {
      const codes = await this.detector.detect(video);
      const value = codes[0]?.rawValue?.trim();
      if (value) {
        this.stop();
        this.scanned.emit(value);
      }
    } catch {
      // Keep scanning until a readable code appears.
    }
  }

  private stop(): void {
    this.closed = true;
    if (this.timer != null) {
      window.clearInterval(this.timer);
      this.timer = null;
    }
    this.stream?.getTracks().forEach((track) => track.stop());
    this.stream = null;
  }
}
