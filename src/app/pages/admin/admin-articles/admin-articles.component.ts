import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ArticleApiDto } from '../../../models/article-api';
import { AdminArticlesService } from '../../../services/admin-articles.service';
import { Router } from '@angular/router';

@Component({
  selector: 'app-admin-articles',
  standalone: true,
  imports: [CommonModule],
  templateUrl: './admin-articles.component.html',
  styleUrl: './admin-articles.component.css',
})
export class AdminArticlesComponent implements OnInit {
  articles: ArticleApiDto[] = [];
  loading = false;
  error: string | null = null;

constructor(private router: Router, private adminArticles: AdminArticlesService) {}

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

  editArticle(id: number) {
    this.router.navigate(['/admin', 'articles', id, 'edit']);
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