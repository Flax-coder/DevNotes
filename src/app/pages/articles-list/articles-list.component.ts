import { CommonModule } from '@angular/common';
import { Component, OnInit, ChangeDetectorRef } from '@angular/core';
import { ArticlesService } from '../../services/articles.service';
import { ArticleApi } from '../../models/article-api';
import { RouterLink } from '@angular/router';
import { finalize } from 'rxjs/operators';


@Component({
  selector: 'app-articles-list',
  standalone: true,
  imports: [CommonModule, RouterLink],
  templateUrl: './articles-list.component.html',
  styleUrls: ['./articles-list.css']
})
export class ArticlesListComponent implements OnInit {
  articles: ArticleApi[] = [];
  loading = true;
  error = '';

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
}
