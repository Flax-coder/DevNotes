import { CommonModule } from '@angular/common';
import { Component, OnDestroy, OnInit, inject } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { Subscription } from 'rxjs';
import { HttpErrorResponse } from '@angular/common/http';

import { ArticlesService } from '../../../../services/articles.service';
import { ArticleApiDto } from '../../../../models/article-api';
import { ImageApiDto } from '../../../../models/image-api';

@Component({
  selector: 'app-search',
  standalone: true,
  imports: [CommonModule, RouterLink],
  templateUrl: './search.component.html',
  styleUrl: './search.component.css',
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

  coverSrc(a: ArticleApiDto): string | null {
    if (a.imageUrl) return a.imageUrl;
    const first = a.images?.[0];
    return first?.path ?? null;
  }

  imageSrc(img: ImageApiDto): string {
    return img.path;
  }
}