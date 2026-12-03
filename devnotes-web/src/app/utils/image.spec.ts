import { clampView, cropRect, initialView, panBy, zoomAt } from './image';

const VIEW = 200;
const landscape = { w: 800, h: 400 }; // coverScale 0.5: a zoom 1 è larga 400 e alta 200
const portrait = { w: 400, h: 1000 }; // coverScale 0.5: a zoom 1 è larga 200 e alta 500

describe('initialView + cropRect', () => {
  it('foto orizzontale: quadrato centrale', () => {
    const v = initialView(landscape, VIEW);
    expect(cropRect(v, landscape, VIEW)).toEqual({ sx: 200, sy: 0, side: 400 });
  });

  it('foto verticale: quadrato spostato verso l\'alto (dove di solito c\'è il viso)', () => {
    const r = cropRect(initialView(portrait, VIEW), portrait, VIEW);
    expect(r.side).toBe(400);
    expect(r.sx).toBe(0);
    expect(r.sy).toBeCloseTo(120); // 20% dei 600 px in più, non 300 (il centro)
  });

  it('foto quadrata: resta intera', () => {
    const img = { w: 300, h: 300 };
    expect(cropRect(initialView(img, VIEW), img, VIEW)).toEqual({ sx: 0, sy: 0, side: 300 });
  });
});

describe('clampView', () => {
  it('non lascia bordi vuoti: la foto copre sempre il riquadro', () => {
    expect(clampView({ x: 50, y: 30, zoom: 1 }, landscape, VIEW)).toEqual({ x: 0, y: 0, zoom: 1 });
    expect(clampView({ x: -999, y: -999, zoom: 1 }, landscape, VIEW)).toEqual({ x: -200, y: 0, zoom: 1 });
  });

  it('tiene lo zoom tra 1 e 4', () => {
    expect(clampView({ x: 0, y: 0, zoom: 0.2 }, landscape, VIEW).zoom).toBe(1);
    expect(clampView({ x: 0, y: 0, zoom: 9 }, landscape, VIEW).zoom).toBe(4);
  });
});

describe('panBy', () => {
  it('sposta la foto entro i limiti', () => {
    const v = panBy({ x: -100, y: 0, zoom: 1 }, 30, 10, landscape, VIEW);
    expect(v).toEqual({ x: -70, y: 0, zoom: 1 });
    expect(panBy(v, 500, 0, landscape, VIEW).x).toBe(0);
  });
});

describe('zoomAt', () => {
  it('il punto sotto il cursore resta fermo', () => {
    const v = { x: -100, y: 0, zoom: 1 };
    const before = cropRect(v, landscape, VIEW);
    const z = zoomAt(v, 2, 50, 50, landscape, VIEW);
    const after = cropRect(z, landscape, VIEW);

    // il punto (50, 50) del riquadro corrisponde allo stesso pixel della foto prima e dopo
    const at = (r: typeof before) => [r.sx + (50 / VIEW) * r.side, r.sy + (50 / VIEW) * r.side];
    expect(at(after)[0]).toBeCloseTo(at(before)[0]);
    expect(at(after)[1]).toBeCloseTo(at(before)[1]);
    expect(after.side).toBeCloseTo(before.side / 2);
  });

  it('tornando a zoom 1 la foto copre di nuovo il riquadro', () => {
    const zoomed = zoomAt({ x: -200, y: 0, zoom: 1 }, 3, 200, 200, landscape, VIEW);
    const back = zoomAt(zoomed, 1, 0, 0, landscape, VIEW);
    expect(back.zoom).toBe(1);
    expect(back.x).toBeGreaterThanOrEqual(-200);
    expect(back.y).toBe(0);
  });
});
