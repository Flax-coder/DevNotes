import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';

/** Un tracciato (stringa "d" di <path>) oppure un cerchio [cx, cy, r]. */
type Shape = string | readonly [number, number, number];

/**
 * Icone a tratto 24x24 disegnate qui, senza librerie esterne né HTML grezzo:
 * il template crea gli elementi SVG, quindi non serve aggirare il sanitizer di Angular.
 * Prendono colore (currentColor) e dimensione dal contesto. Sono decorative (aria-hidden):
 * un pulsante con sola icona deve avere un aria-label.
 */
const ICONS = {
  home: ['M3 10.5 12 3l9 7.5', 'M5 9.5V21h14V9.5', 'M10 21v-6h4v6'],
  feed: ['M4 11a9 9 0 0 1 9 9', 'M4 4a16 16 0 0 1 16 16', [5, 19, 1]],
  search: [[11, 11, 7], 'm20 20-3.5-3.5'],
  notes: ['M6 3h10l4 4v14H6z', 'M15 3v5h5', 'M9 13h7M9 17h5'],
  shield: ['M12 3 4 6v6c0 5 3.5 8 8 9 4.5-1 8-4 8-9V6z', 'm9 12 2 2 4-4'],
  settings: ['M4 7h9M17 7h3M4 17h3M11 17h9', [15, 7, 2], [9, 17, 2]],
  users: [[9, 8, 3.5], 'M3 20a6 6 0 0 1 12 0', 'M16 4.5a3.5 3.5 0 0 1 0 7M21 20a6 6 0 0 0-4-5.6'],
  tag: ['M5 9h14M5 15h14M10 4 8 20M16 4l-2 16'],
  folder: ['M3 6h6l2 2h10v11H3z'],
  inbox: ['M3 13h5l1 3h6l1-3h5', 'M5 5h14l2 8v6H3v-6z'],
  sun: [[12, 12, 4], 'M12 2v2M12 20v2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M2 12h2M20 12h2M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4'],
  moon: ['M20 14.5A8 8 0 1 1 9.5 4a6.5 6.5 0 0 0 10.5 10.5z'],
  heart: ['M12 20s-7-4.4-7-10a4 4 0 0 1 7-2.6A4 4 0 0 1 19 10c0 5.6-7 10-7 10z'],
  comment: ['M4 5h16v11H9l-5 4z'],
  clock: [[12, 12, 8.5], 'M12 7.5V12l3 2'],
  pen: ['M4 20h4L19 9l-4-4L4 16z', 'm13.5 6.5 4 4'],
  menu: ['M4 6h16M4 12h16M4 18h16'],
  close: ['M6 6l12 12M18 6 6 18'],
  user: [[12, 8, 4], 'M4 21a8 8 0 0 1 16 0'],
  logout: ['M14 4h5v16h-5', 'M10 8l-4 4 4 4M6 12h10'],
  plus: ['M12 5v14M5 12h14'],
  arrowRight: ['M5 12h14M13 6l6 6-6 6'],
  arrowLeft: ['M19 12H5M11 6l-6 6 6 6'],
  calendar: ['M4 6h16v15H4z', 'M4 10h16M8 3v4M16 3v4'],
  link: ['M10 14a4 4 0 0 0 5.7 0l3-3a4 4 0 0 0-5.7-5.7l-1 1', 'M14 10a4 4 0 0 0-5.7 0l-3 3a4 4 0 0 0 5.7 5.7l1-1'],
  edit: ['M4 20h4L19 9l-4-4L4 16z'],
  flag: ['M5 21V4', 'M5 4h11l-2 4 2 4H5'],
} satisfies Record<string, readonly Shape[]>;

export type IconName = keyof typeof ICONS;

@Component({
  selector: 'app-icon',
  standalone: true,
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { 'aria-hidden': 'true' },
  template: `
    <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24" [attr.width]="size()" [attr.height]="size()"
         fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">
      @for (s of paths(); track $index) {
        @if (typeof s === 'string') {
          <svg:path [attr.d]="s" />
        } @else {
          <svg:circle [attr.cx]="s[0]" [attr.cy]="s[1]" [attr.r]="s[2]" />
        }
      }
    </svg>
  `,
  styles: [`:host { display: inline-flex; flex: none; line-height: 0; }`],
})
export class IconComponent {
  readonly name = input.required<IconName>();
  readonly size = input(18);

  readonly paths = computed<readonly Shape[]>(() => ICONS[this.name()]);
}
