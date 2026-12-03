import { CommonModule } from '@angular/common';
import { Component, OnInit, inject } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';

import { AdminArticlesService } from '../../../services/admin-articles.service';
import { AdminArticleDto, UpdateAdminArticleRequest } from '../../../models/admin-article-api';
import { DEFAULT_NOTE_TYPE, NOTE_TYPES, NoteType } from '../../../models/note-type';

import { MarkdownEditorComponent } from '../../../shared/markdown-editor/markdown-editor.component';
import { IconComponent } from '../../../shared/icon/icon.component';

@Component({
  selector: 'app-admin-article-edit',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, RouterLink, MarkdownEditorComponent, IconComponent],
  templateUrl: './admin-article-edit.component.html',
  styleUrl: '../../../shared/editor-form.css',
})
export class AdminArticleEditComponent implements OnInit {
  private fb = inject(FormBuilder);
  private route = inject(ActivatedRoute);
  private router = inject(Router);
  private adminArticles = inject(AdminArticlesService);

  id!: number;

  loading = false;
  saving = false;
  error: string | null = null;

  article: AdminArticleDto | null = null;
  readonly noteTypes = NOTE_TYPES;

  form = this.fb.group({
    title: ['', [Validators.required, Validators.maxLength(100)]],
    subtitle: ['', [Validators.maxLength(100)]],
    body: ['', [Validators.required]],
    status: ['PUBLISHED' as 'PUBLISHED' | 'HIDDEN'],
    noteType: [DEFAULT_NOTE_TYPE as NoteType],
  });

  ngOnInit(): void {
    const rawId = this.route.snapshot.paramMap.get('id');
    this.id = rawId ? Number(rawId) : NaN;

    if (!this.id || Number.isNaN(this.id)) {
      this.error = 'ID articolo non valido.';
      return;
    }

    this.loadAll();
  }

  private loadAll() {
    this.loading = true;
    this.error = null;

    this.adminArticles.getArticleById(this.id).subscribe({
      next: (art) => {
        this.article = art;

        this.form.patchValue({
          title: art.title ?? '',
          subtitle: art.subtitle ?? '',
          body: art.body ?? '',
          status: art.status ?? 'PUBLISHED',
          noteType: art.noteType ?? DEFAULT_NOTE_TYPE,
        });

        this.loading = false;
      },
      error: () => {
        this.error = 'Errore nel caricamento dell’articolo.';
        this.loading = false;
      },
    });
  }

  save() {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    this.saving = true;
    this.error = null;

    const v = this.form.value;

    const payload: UpdateAdminArticleRequest = {
      title: v.title ?? null,
      subtitle: v.subtitle ?? null,
      body: v.body ?? null,
      status: v.status ?? null,
      noteType: v.noteType ?? null,
    };

    this.adminArticles.updateArticle(this.id, payload).subscribe({
      next: () => {
        this.saving = false;
        this.router.navigate(['/admin', 'articles']);
      },
      error: (err) => {
        this.error = err?.error?.message || 'Errore nel salvataggio.';
        this.saving = false;
      },
    });
  }

  cancel() {
    this.router.navigate(['/admin', 'articles']);
  }
}