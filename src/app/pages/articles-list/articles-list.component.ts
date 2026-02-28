import { CommonModule } from '@angular/common';
import { Component, OnInit, ChangeDetectorRef, inject } from '@angular/core';
import { ArticlesService } from '../../services/articles.service';
import { ArticleApiDto } from '../../models/article-api';
import { RouterLink } from '@angular/router';
import { finalize } from 'rxjs/operators';
import { AuthService } from '../../auth/auth.service';


@Component({
  selector: 'app-articles-list',
  standalone: true,
  imports: [CommonModule, RouterLink],
  templateUrl: './articles-list.component.html',
  styleUrls: ['./articles-list.css']
})
export class ArticlesListComponent implements OnInit {
  articles: ArticleApiDto[] = [];
  loading = true;
  error = '';
  auth = inject(AuthService);

  constructor(private articlesService: ArticlesService, private cdr: ChangeDetectorRef) {}

  ngOnInit() {
    this.loading = true;

    this.articlesService.getAll()
      .pipe(
        finalize(() => this.loading = false)
      )
      .subscribe({
        next: data => this.articles = data ?? [],
        error: () => this.error = 'Errore nel caricare gli articoli'
      });
  }

  getCoverUrl(a: ArticleApiDto): string | null {

    const path = a.images
      ?.find(img => img?.path?.trim())
      ?.path
      ?.trim();

    return path ? path : null;
  }
}
