import {
  AfterViewInit, ChangeDetectionStrategy, Component, ElementRef, OnDestroy, OnInit,
  effect, input, output, signal, viewChild,
} from '@angular/core';

import {
  CropView, ImageSize, MAX_ZOOM, clampView, cropRect, exportSquare, initialView, loadBitmap, panBy, zoomAt,
} from '../../utils/image';

/** Lato del riquadro di ritaglio, in px "logici" (sullo schermo può essere più piccolo). */
const VIEW = 280;

/**
 * Finestra per inquadrare la foto profilo: trascinamento (mouse, touch, pinch per lo zoom),
 * rotellina, slider e tastiera. Emette la parte scelta già ridotta a 256×256.
 * I calcoli dell'inquadratura sono funzioni pure in utils/image.ts (testate lì).
 */
@Component({
  selector: 'app-avatar-cropper',
  standalone: true,
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './avatar-cropper.component.html',
  styleUrl: './avatar-cropper.component.css',
})
export class AvatarCropperComponent implements OnInit, AfterViewInit, OnDestroy {
  readonly file = input.required<Blob>();
  readonly saved = output<Blob>();
  readonly cancelled = output<void>();

  readonly maxZoom = MAX_ZOOM;

  readonly bitmap = signal<ImageBitmap | null>(null);
  readonly view = signal<CropView>({ x: 0, y: 0, zoom: 1 });
  readonly error = signal<string | null>(null);
  readonly saving = signal(false);

  private readonly canvas = viewChild.required<ElementRef<HTMLCanvasElement>>('canvas');
  private readonly viewport = viewChild.required<ElementRef<HTMLElement>>('viewport');

  /** Dita (o mouse) appoggiati sul riquadro: con due si fa il pinch. */
  private pointers = new Map<number, { x: number; y: number }>();
  private pinchDistance = 0;

  constructor() {
    effect(() => this.draw());
  }

  async ngOnInit(): Promise<void> {
    try {
      const bmp = await loadBitmap(this.file());
      this.bitmap.set(bmp);
      this.view.set(initialView(this.size(bmp), VIEW));
    } catch {
      this.error.set('Impossibile leggere questa immagine.');
    }
  }

  ngAfterViewInit(): void {
    this.viewport().nativeElement.focus();
  }

  ngOnDestroy(): void {
    this.bitmap()?.close();
  }

  // --- Mouse e touch ---------------------------------------------------------

  onPointerDown(e: PointerEvent): void {
    if (!this.bitmap()) return;
    this.viewport().nativeElement.setPointerCapture(e.pointerId);
    this.pointers.set(e.pointerId, { x: e.clientX, y: e.clientY });
    if (this.pointers.size === 2) this.pinchDistance = this.distance();
  }

  onPointerMove(e: PointerEvent): void {
    const prev = this.pointers.get(e.pointerId);
    const bmp = this.bitmap();
    if (!prev || !bmp) return;
    this.pointers.set(e.pointerId, { x: e.clientX, y: e.clientY });

    const k = this.scaleFactor();
    if (this.pointers.size === 1) {
      this.view.update((v) => panBy(v, (e.clientX - prev.x) * k, (e.clientY - prev.y) * k, this.size(bmp), VIEW));
    } else if (this.pointers.size === 2 && this.pinchDistance > 0) {
      const d = this.distance();
      const [cx, cy] = this.toView(this.midpoint());
      this.view.update((v) => zoomAt(v, v.zoom * (d / this.pinchDistance), cx, cy, this.size(bmp), VIEW));
      this.pinchDistance = d;
    }
  }

  onPointerUp(e: PointerEvent): void {
    this.pointers.delete(e.pointerId);
    this.pinchDistance = this.pointers.size === 2 ? this.distance() : 0;
  }

  onWheel(e: WheelEvent): void {
    const bmp = this.bitmap();
    if (!bmp) return;
    e.preventDefault();
    const [cx, cy] = this.toView({ x: e.clientX, y: e.clientY });
    this.view.update((v) => zoomAt(v, v.zoom * Math.exp(-e.deltaY * 0.0015), cx, cy, this.size(bmp), VIEW));
  }

  // --- Slider e tastiera -----------------------------------------------------

  onSlider(e: Event): void {
    this.zoomCenter(Number((e.target as HTMLInputElement).value));
  }

  /** Frecce = sposta (con Maiusc di più), + e − = zoom, Invio = salva. */
  onKeydown(e: KeyboardEvent): void {
    const bmp = this.bitmap();
    if (!bmp) return;
    const step = e.shiftKey ? 40 : 10;
    const moves: Record<string, [number, number]> = {
      ArrowLeft: [step, 0], ArrowRight: [-step, 0], ArrowUp: [0, step], ArrowDown: [0, -step],
    };

    if (moves[e.key]) {
      const [dx, dy] = moves[e.key];
      this.view.update((v) => panBy(v, dx, dy, this.size(bmp), VIEW));
    } else if (e.key === '+' || e.key === '=') {
      this.zoomCenter(this.view().zoom * 1.1);
    } else if (e.key === '-') {
      this.zoomCenter(this.view().zoom / 1.1);
    } else if (e.key === 'Enter') {
      this.save();
    } else {
      return;
    }
    e.preventDefault();
  }

  async save(): Promise<void> {
    const bmp = this.bitmap();
    if (!bmp || this.saving()) return;
    this.saving.set(true);
    try {
      const blob = await exportSquare(bmp, cropRect(this.view(), this.size(bmp), VIEW));
      this.saved.emit(blob);
    } catch {
      this.error.set('Impossibile elaborare questa immagine.');
    } finally {
      this.saving.set(false);
    }
  }

  // --- Interni ----------------------------------------------------------------

  private zoomCenter(zoom: number): void {
    const bmp = this.bitmap();
    if (!bmp) return;
    this.view.update((v) => zoomAt(v, zoom, VIEW / 2, VIEW / 2, this.size(bmp), VIEW));
  }

  /** Ridisegna la foto ogni volta che cambia l'inquadratura (nitida anche su schermi ad alta densità). */
  private draw(): void {
    // Finché la foto non è decodificata non c'è niente da disegnare (e la vista potrebbe non essere pronta).
    const bmp = this.bitmap();
    if (!bmp) return;
    const v = clampView(this.view(), this.size(bmp), VIEW);
    const c = this.canvas().nativeElement;

    const dpr = window.devicePixelRatio || 1;
    const px = Math.round(VIEW * dpr);
    if (c.width !== px) {
      c.width = px;
      c.height = px;
    }
    const ctx = c.getContext('2d');
    if (!ctx) return;

    const s = (VIEW / Math.min(bmp.width, bmp.height)) * v.zoom;
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    ctx.clearRect(0, 0, VIEW, VIEW);
    ctx.imageSmoothingQuality = 'high';
    ctx.drawImage(bmp, v.x, v.y, bmp.width * s, bmp.height * s);
  }

  private size(bmp: ImageBitmap): ImageSize {
    return { w: bmp.width, h: bmp.height };
  }

  /** Px dello schermo → px del riquadro (su mobile il riquadro può essere più stretto di VIEW). */
  private scaleFactor(): number {
    const width = this.viewport().nativeElement.getBoundingClientRect().width;
    return width > 0 ? VIEW / width : 1;
  }

  private toView(p: { x: number; y: number }): [number, number] {
    const rect = this.viewport().nativeElement.getBoundingClientRect();
    const k = this.scaleFactor();
    return [(p.x - rect.left) * k, (p.y - rect.top) * k];
  }

  private distance(): number {
    const [a, b] = [...this.pointers.values()];
    return Math.hypot(a.x - b.x, a.y - b.y);
  }

  private midpoint(): { x: number; y: number } {
    const [a, b] = [...this.pointers.values()];
    return { x: (a.x + b.x) / 2, y: (a.y + b.y) / 2 };
  }
}
