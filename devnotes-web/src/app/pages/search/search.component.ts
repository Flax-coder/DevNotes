import { CommonModule } from '@angular/common';
import { Component, DestroyRef, OnInit, inject } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { HttpErrorResponse } from '@angular/common/http';
import { catchError, of } from 'rxjs';

import { ArticlesService } from '../../services/articles.service';
import { TagsService } from '../../services/tags.service';
import { UsersService } from '../../services/users.service';
import { TagUsage } from '../../models/tag';
import { UserSummary } from '../../models/user-summary';
import { AvatarComponent } from '../../shared/avatar/avatar.component';
import { ArticleApiDto } from '../../models/article-api';
import { PostCardComponent } from '../../shared/post-card/post-card.component';
import { SidePanelComponent } from '../../shared/side-panel/side-panel.component';

/**
 * /cerca?q=...: in cima i tag e le persone che corrispondono, poi le note
 * (le più pertinenti prima), 10 alla volta con «Carica altri».
 */
@Component({
  selector: 'app-search',
  standalone: true,
  imports: [CommonModule, RouterLink, PostCardComponent, SidePanelComponent, AvatarComponent],
  templateUrl: './search.component.html',
  styleUrl: './search.component.css',
})
export class SearchComponent implements OnInit {
  static readonly PAGE_SIZE = 10;

  private route = inject(ActivatedRoute);
  private articlesService = inject(ArticlesService);
  private tagsService = inject(TagsService);
  private usersService = inject(UsersService);
  private destroyRef = inject(DestroyRef);

  loading = false;
  loadingMore = false;
  error: string | null = null;

  q = '';
  items: ArticleApiDto[] = [];
  hasNext = false;
  tags: TagUsage[] = [];
  people: UserSummary[] = [];
  private nextPage = 0;

  ngOnInit(): void {
    // Una nuova ricerca dalla barra in alto cambia solo il parametro: si riparte da capo.
    this.route.queryParamMap.pipe(takeUntilDestroyed(this.destroyRef)).subscribe((pm) => {
      this.q = (pm.get('q') ?? '').trim();
      this.items = [];
      this.hasNext = false;
      this.tags = [];
      this.people = [];
      this.nextPage = 0;
      this.error = null;
      this.loadingMore = false;
      this.loading = !!this.q;
      if (this.q) {
        this.loadPage();
        this.loadTagsAndPeople();
      }
    });
  }

  /** Sezioni in cima: se falliscono non si mostra niente, le note restano la parte principale. */
  private loadTagsAndPeople(): void {
    const q = this.q;
    this.tagsService.suggest(q, 8).pipe(catchError(() => of([]))).subscribe((tags) => {
      if (q === this.q) this.tags = tags;
    });
    this.usersService.search(q, 5).pipe(catchError(() => of([]))).subscribe((people) => {
      if (q === this.q) this.people = people;
    });
  }

  loadMore(): void {
    if (this.loadingMore || !this.hasNext) return;
    this.loadingMore = true;
    this.loadPage();
  }

  private loadPage(): void {
    const q = this.q;
    this.articlesService.search(q, this.nextPage, SearchComponent.PAGE_SIZE).subscribe({
      next: (page) => {
        if (q !== this.q) return;          // risposta di una ricerca precedente
        this.items = [...this.items, ...page.items];
        this.hasNext = page.hasNext;
        this.nextPage = page.page + 1;
        this.loading = false;
        this.loadingMore = false;
      },
      error: (err: unknown) => {
        if (q !== this.q) return;
        this.error =
          err instanceof HttpErrorResponse
            ? (err.error?.message ?? err.message)
            : 'Errore durante la ricerca.';
        this.loading = false;
        this.loadingMore = false;
      },
    });
  }
}
