import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import { RouterLink } from '@angular/router';

import { ArticleApiDto } from '../../models/article-api';
import { reactionEmoji } from '../../models/reaction';
import { readingMinutes, timeAgo } from '../../utils/time';
import { AvatarComponent } from '../avatar/avatar.component';
import { IconComponent } from '../icon/icon.component';
import { NoteTypeBadgeComponent } from '../note-type-badge/note-type-badge.component';

/**
 * Un articolo in una lista (home, feed, tag, profilo): autore, titolo, tag, contatori.
 * Le reazioni si vedono come riepilogo (emoji più usate + totale): per reagire si apre l'articolo.
 */
@Component({
  selector: 'app-post-card',
  standalone: true,
  imports: [RouterLink, AvatarComponent, IconComponent, NoteTypeBadgeComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './post-card.component.html',
  styleUrl: './post-card.component.css',
})
export class PostCardComponent {
  readonly article = input.required<ArticleApiDto>();

  readonly topEmoji = computed(() => (this.article().topReactions ?? []).map(reactionEmoji));
  readonly when = computed(() => timeAgo(this.article().publishDate));
  readonly minutes = computed(() => readingMinutes(this.article().body));
  readonly cover = computed(() =>
    this.article().images?.map((i) => i?.path?.trim()).find((p) => !!p) ?? null,
  );
}
