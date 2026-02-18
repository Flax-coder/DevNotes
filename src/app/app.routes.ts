import { Routes } from '@angular/router';
import { ArticlesListComponent } from './pages/articles-list/articles-list.component';
import { ArticleDetailComponent } from './pages/article-detail/article-detail.component';

export const routes: Routes = [
  { path: '', component: ArticlesListComponent, pathMatch: 'full' },
  { path: 'articles/:id', component: ArticleDetailComponent },
  { path: '**', redirectTo: '' },
];

