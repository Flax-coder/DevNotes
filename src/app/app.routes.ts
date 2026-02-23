import { Routes } from '@angular/router';

import { ArticlesListComponent } from './pages/articles-list/articles-list.component';
import { ArticleDetailComponent } from './pages/article-detail/article-detail.component';
import { LoginComponent } from './pages/login/login.component';
import { RegisterComponent } from './pages/register/register.component';
import { ArticleCreateComponent } from './pages/article-create/article-create';
import { ReviewComponent } from './pages/review/review.component';
import { WriterArticlesComponent } from './pages/writer/writer-articles.component';
import { roleGuard } from './auth/role.guard';

export const routes: Routes = [

  { path: '', component: ArticlesListComponent, pathMatch: 'full' },

  {
    path: 'articles/create',
    component: ArticleCreateComponent,
    canActivate: [roleGuard('WRITER', 'ADMIN')],
  },

  {
    path: 'review',
    component: ReviewComponent,
    canActivate: [roleGuard('REVISOR', 'ADMIN')],
  },

  { path: 'articles/:id', component: ArticleDetailComponent },

  { path: 'login', component: LoginComponent },
  { path: 'register', component: RegisterComponent },

  
  {
    path: 'writer/articles',
    component: WriterArticlesComponent,
    canActivate: [roleGuard('WRITER', 'ADMIN')],
  },
  
  { path: '**', redirectTo: '' },
];




