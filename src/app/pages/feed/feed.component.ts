import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { Component, OnInit } from '@angular/core';
import { ArticleApiDto } from '../../models/article-api';
import { ArticlesService } from '../../services/articles.service';

@Component({
  selector: 'app-feed',
  standalone: true,
  imports: [CommonModule, RouterLink],
  templateUrl: './feed.component.html',
  styleUrls: ['./feed.component.css'],
})
export class FeedComponent implements OnInit {
  articles: ArticleApiDto[] = [];

  loading = true;
  errorMessage = '';

  constructor(private articlesService: ArticlesService) {}

  ngOnInit(): void {
    this.loadFeed();
  }

  loadFeed(): void {
    this.loading = true;
    this.errorMessage = '';

    this.articlesService.getFeed().subscribe({
      next: (articles) => {
        this.articles = articles;
        this.loading = false;
      },
      error: (err) => {
        console.error('FEED ERROR:', err);
        this.errorMessage = 'Errore durante il caricamento del feed.';
        this.loading = false;
      },
    });
  }

  toggleLike(article: ArticleApiDto): void {
    this.articlesService.toggleLike(article.id).subscribe({
      next: (response) => {
        article.likedByCurrentUser = response.liked;
        article.likesCount = response.likesCount;
      },
      error: (err) => {
        console.error('LIKE ERROR:', err);
      },
    });
  }
}