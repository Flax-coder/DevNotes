import { Component, inject, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterModule } from '@angular/router';
import { ArticlesService } from '../../services/articles.service';
import { ArticleApiDto } from '../../models/article-api';

@Component({
  selector: 'app-review',
  standalone: true,
  imports: [CommonModule, RouterModule],
  templateUrl: './review.component.html',
  styleUrl: './review.component.css',
})
export class ReviewComponent implements OnInit {
  private articles = inject(ArticlesService);

  loading = false;
  error = '';
  items: ArticleApiDto[] = [];

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.loading = true;
    this.error = '';

    this.articles.getPending().subscribe({
      next: (res) => (this.items = res ?? []),
      error: () => (this.error = 'Errore nel caricamento degli articoli in revisione'),
      complete: () => (this.loading = false),
    });
  }

  accept(id: number): void {
    this.articles.accept(id).subscribe({
      next: () => this.items = this.items.filter(a => a.id !== id),
      error: () => this.error = 'Errore durante accettazione',
    });
  }

  reject(id: number): void {
    this.articles.reject(id).subscribe({
      next: () => this.items = this.items.filter(a => a.id !== id),
      error: () => this.error = 'Errore durante rifiuto',
    });
  }
}