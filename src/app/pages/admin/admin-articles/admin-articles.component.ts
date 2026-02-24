import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { AdminArticlesService, AdminArticleDto } from '../../../services/admin-articles.service';

@Component({
  selector: 'app-admin-articles',
  standalone: true,
  imports: [CommonModule],
  templateUrl: './admin-articles.component.html',
  styleUrl: './admin-articles.component.css',
})
export class AdminArticlesComponent implements OnInit {
  articles: AdminArticleDto[] = [];
  loading = false;
  error: string | null = null;

  constructor(private adminArticles: AdminArticlesService) {}

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.loading = true;
    this.error = null;

    this.adminArticles.getArticles().subscribe({
      next: (data) => { this.articles = data; this.loading = false; },
      error: () => { this.error = 'Errore nel caricamento articoli.'; this.loading = false; }
    });
  }

  deleteArticle(id: number, title: string): void {
    const sure = confirm(`Eliminare l'articolo "${title}"?`);
    if (!sure) return;

    this.adminArticles.deleteArticle(id).subscribe({
      next: () => this.articles = this.articles.filter(a => a.id !== id),
      error: () => this.error = 'Errore nell’eliminazione articolo.',
    });
  }
}