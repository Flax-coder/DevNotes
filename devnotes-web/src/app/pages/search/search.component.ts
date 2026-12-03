import { CommonModule } from '@angular/common';
import { Component, OnDestroy, OnInit, inject } from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import { Subscription } from 'rxjs';
import { HttpErrorResponse } from '@angular/common/http';

import { ArticlesService } from '../../services/articles.service';
import { ArticleApiDto } from '../../models/article-api';
import { PostCardComponent } from '../../shared/post-card/post-card.component';
import { SidePanelComponent } from '../../shared/side-panel/side-panel.component';

@Component({
  selector: 'app-search',
  standalone: true,
  imports: [CommonModule, PostCardComponent, SidePanelComponent],
  templateUrl: './search.component.html',
})
export class SearchComponent implements OnInit, OnDestroy {
  private route = inject(ActivatedRoute);
  private articlesService = inject(ArticlesService);

  loading = false;
  error: string | null = null;

  q = '';
  items: ArticleApiDto[] = [];

  private sub?: Subscription;

  ngOnInit(): void {
    this.sub = this.route.queryParamMap.subscribe((pm) => {
      this.q = (pm.get('q') ?? '').trim();
      this.load();
    });
  }

  ngOnDestroy(): void {
    this.sub?.unsubscribe();
  }

  load() {
    if (!this.q) {
      this.items = [];
      this.loading = false;
      return;
    }
    this.loading = true;
    this.error = null;

    this.articlesService.search(this.q).subscribe({
      next: (data: ArticleApiDto[]) => {
        this.items = data ?? [];
        this.loading = false;
      },
      error: (err: unknown) => {
        this.error =
          err instanceof HttpErrorResponse
            ? (err.error?.message ?? err.message)
            : 'Errore durante la ricerca.';
        this.loading = false;
      },
    });
  }
}
