import { Routes } from '@angular/router';

import { ArticlesListComponent } from './pages/articles-list/articles-list.component';
import { LoginComponent } from './pages/login/login.component';
import { RegisterComponent } from './pages/register/register.component';
import { ModerationComponent } from './pages/moderation/moderation.component';
import { WriterArticlesComponent } from './pages/writer/writer-articles.component';
import { roleGuard } from './auth/role.guard';
import { authGuard } from './auth/auth.guard';
import { SearchComponent } from './pages/search/search.component';
import { FeedComponent } from './pages/feed/feed.component';

export const routes: Routes = [

  { path: '', component: ArticlesListComponent, pathMatch: 'full' },
  
  { path: 'search', component: SearchComponent },

  {
    path: 'feed',
    component: FeedComponent,
    canActivate: [authGuard],
  },

  // Nel modello social pubblica chiunque sia registrato.
  {
    path: 'articles/create',
    // Caricata solo quando serve: contiene l'editor Markdown (marked, DOMPurify, highlight.js)
    loadComponent: () => import('./pages/article-create/article-create').then(m => m.ArticleCreateComponent),
    canActivate: [authGuard],
  },

  {
    path: 'profile',
    loadComponent: () => import('./pages/profile/profile.component').then(m => m.ProfileComponent),
    canActivate: [authGuard],
  },

  {
    path: 'moderation',
    component: ModerationComponent,
    canActivate: [roleGuard('MODERATOR', 'ADMIN')],
  },
  // Vecchio indirizzo della pagina di revisione.
  { path: 'review', redirectTo: 'moderation', pathMatch: 'full' },

  // Lazy: il rendering Markdown pesa ~170 kB e serve solo qui, non nella home
  {
    path: 'articles/:id',
    loadComponent: () => import('./pages/article-detail/article-detail.component').then(m => m.ArticleDetailComponent),
  },

  // Profilo pubblico (es. /u/flavio_trettenero), visibile anche senza login.
  {
    path: 'u/:handle',
    loadComponent: () =>
      import('./pages/public-profile/public-profile.component').then(m => m.PublicProfileComponent),
  },
  // Articoli con un tag (es. /tag/spring-boot), visibile anche senza login.
  {
    path: 'tag/:name',
    loadComponent: () =>
      import('./pages/tag-articles/tag-articles.component').then(m => m.TagArticlesComponent),
  },
  {
    path: 'u/:handle/followers',
    data: { kind: 'followers' },
    loadComponent: () =>
      import('./pages/follow-list/follow-list.component').then(m => m.FollowListComponent),
  },
  {
    path: 'u/:handle/following',
    data: { kind: 'following' },
    loadComponent: () =>
      import('./pages/follow-list/follow-list.component').then(m => m.FollowListComponent),
  },
  { path: 'login', component: LoginComponent },
  { path: 'register', component: RegisterComponent },
  // Recupero password: richiesta del link e scelta della nuova password (dal link nell'email).
  {
    path: 'password-dimenticata',
    title: 'Password dimenticata · DevNotes',
    loadComponent: () =>
      import('./pages/forgot-password/forgot-password.component').then(m => m.ForgotPasswordComponent),
  },
  // Conferma dell'email (registrazione o cambio email dal profilo), dal link nell'email.
  {
    path: 'conferma-email',
    title: 'Conferma email · DevNotes',
    loadComponent: () =>
      import('./pages/confirm-email/confirm-email.component').then(m => m.ConfirmEmailComponent),
  },
  {
    path: 'reimposta-password',
    title: 'Nuova password · DevNotes',
    loadComponent: () =>
      import('./pages/reset-password/reset-password.component').then(m => m.ResetPasswordComponent),
  },
  {
  path: 'career-request',
  loadComponent: () =>
    import('./pages/career-request/career-request.component')
      .then(m => m.CareerRequestComponent),
    canActivate: [authGuard],
  },

  
  {
    path: 'writer/articles',
    component: WriterArticlesComponent,
    canActivate: [authGuard],
  },

  {
    path: 'writer/articles/:id/edit',
    loadComponent: () => import('./pages/writer/article-edit/article-edit.component').then(m => m.ArticleEditComponent),
    canActivate: [authGuard],
  },

  {
    path: 'admin',
    canActivate: [roleGuard('ADMIN')],
    children: [
      { path: '', redirectTo: 'users', pathMatch: 'full' },

      {
        path: 'users',
        loadComponent: () =>
          import('./pages/admin/admin-users/admin-users.component')
            .then(m => m.AdminUsersComponent),
      },
      {
        path: 'messages',
        loadComponent: () =>
          import('./pages/admin/admin-messages/admin-messages.component')
            .then(m => m.AdminMessagesComponent),
      },
      {
        path: 'articles',
        loadComponent: () =>
          import('./pages/admin/admin-articles/admin-articles.component')
        .then(m => m.AdminArticlesComponent),
      },
      {
        path: 'articles/:id/edit',
        loadComponent: () =>
          import('./pages/admin/admin-article-edit/admin-article-edit.component')
            .then(m => m.AdminArticleEditComponent),
      },
    ],
  },

  // Pagine del footer (testi statici, caricate solo quando servono).
  ...([
    ['informazioni', 'about', 'Informazioni'],
    ['linee-guida', 'guidelines', 'Linee guida della community'],
    ['privacy', 'privacy', 'Privacy'],
    ['termini', 'terms', "Termini d'uso"],
  ] as const).map(([path, page, title]) => ({
    path,
    title: `${title} · DevNotes`,
    data: { page },
    loadComponent: () => import('./pages/site-info/site-info.component').then(m => m.SiteInfoComponent),
  })),

  { path: '**', redirectTo: '' },
];




