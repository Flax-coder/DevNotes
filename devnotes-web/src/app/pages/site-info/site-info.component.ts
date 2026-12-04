import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { map } from 'rxjs';

import { NOTE_TYPES } from '../../models/note-type';
import { SITE } from '../../site';

export type SiteInfoPage = 'about' | 'guidelines' | 'privacy' | 'terms';

/** Pagine del footer: Informazioni, Linee guida, Privacy, Termini. Quale mostrare lo dice la rotta (data.page). */
@Component({
  selector: 'app-site-info',
  standalone: true,
  imports: [RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './site-info.component.html',
  styleUrl: './site-info.component.css',
})
export class SiteInfoComponent {
  readonly site = SITE;
  readonly noteTypes = NOTE_TYPES;
  readonly page = toSignal(
    inject(ActivatedRoute).data.pipe(map((d) => d['page'] as SiteInfoPage)),
    { initialValue: 'about' as SiteInfoPage },
  );
}
