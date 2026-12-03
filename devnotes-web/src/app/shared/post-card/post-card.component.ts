import { ChangeDetectionStrategy, Component, computed, input, output } from '@angular/core';
import { RouterLink } from '@angular/router';

import { ArticleApiDto } from '../../models/article-api';
import { readingMinutes, timeAgo } from '../../utils/time';
import { AvatarComponent } from '../avatar/avatar.component';
import { IconComponent } from '../icon/icon.component';

/**
 * Un articolo in una lista (home, feed, tag, profilo): autore, titolo, tag, contatori.
 * Il like è un pulsante solo se il genitore lo gestisce ([likeable]); altrimenti è un contatore.
 */
@Component({
  selector: 'app-post-card',
  standalone: true,
  imports: [RouterLink, AvatarComponent, IconComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './post-card.component.html',
  styleUrl: './post-card.component.css',
})
export class PostCardComponent {
  readonly article = input.required<ArticleApiDto>();
  /** Mostra il like come pulsante (serve un utente loggato e un genitore che gestisca l'evento). */
  readonly likeable = input(false);
  readonly like = output<ArticleApiDto>();

  readonly when = computed(() => timeAgo(this.article().publishDate));
  readonly minutes = computed(() => readingMinutes(this.article().body));
  readonly cover = computed(() =>
    this.article().images?.map((i) => i?.path?.trim()).find((p) => !!p) ?? null,
  );
}
