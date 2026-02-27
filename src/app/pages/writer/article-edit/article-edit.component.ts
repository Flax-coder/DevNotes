import { CommonModule } from '@angular/common';
import { Component } from '@angular/core';
import { FormBuilder, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterModule } from '@angular/router';

import { ArticlesService } from '../../../services/articles.service';
import { CategoryDto } from '../../../models/category.dto';
import { ImageApiDto } from '../../../models/image-api';

@Component({
  selector: 'app-article-edit',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, RouterModule],
  templateUrl: './article-edit.component.html',
  styleUrls: ['./article-edit.component.css'],
})
export class ArticleEditComponent {
  id!: number;

  loading = true;
  saving = false;

  uploading = false;
  deleting = new Set<number>();

  error: string | null = null;

  categories: CategoryDto[] = [];

  images: ImageApiDto[] = [];
  newFile: File | null = null;

  form: FormGroup;

  constructor(
    private fb: FormBuilder,
    private route: ActivatedRoute,
    private router: Router,
    private articles: ArticlesService
  ) {
    this.form = this.fb.group({
      title: ['', [Validators.required, Validators.maxLength(160)]],
      content: ['', [Validators.required]],
      categoryId: ['', [Validators.required]],
    });
  }

  ngOnInit(): void {
    this.id = Number(this.route.snapshot.paramMap.get('id'));
    this.loading = true;
    this.error = null;

    this.articles.getCategories().subscribe({
      next: (cats) => (this.categories = cats ?? []),
      error: () => (this.categories = []),
    });

    this.articles.getWriterArticleById(this.id).subscribe({
      next: (a: any) => {
        this.form.patchValue({
          title: a?.title ?? '',
          content: a?.content ?? a?.body ?? '',
          categoryId: a?.category?.id ?? '',
        });

        this.refreshImages();
        this.loading = false;
      },
      error: () => {
        this.error = 'Non puoi modificare questo articolo (o non esiste).';
        this.loading = false;
      },
    });
  }

  refreshImages(): void {
    this.articles.getImages(this.id).subscribe({
      next: (imgs) => (this.images = (imgs ?? []).filter(Boolean)),
      error: () => (this.images = []),
    });
  }

  // input file: aggiungi immagine
  onNewFileChange(ev: Event): void {
    const input = ev.target as HTMLInputElement;
    this.newFile = input.files && input.files.length ? input.files[0] : null;
  }

  uploadNewImage(): void {
    if (!this.newFile) return;

    this.uploading = true;
    this.error = null;

    this.articles.uploadImage(this.id, this.newFile).subscribe({
      next: () => {
        this.newFile = null;
        this.uploading = false;
        this.refreshImages();
      },
      error: () => {
        this.error = 'Errore durante il caricamento immagine.';
        this.uploading = false;
      },
    });
  }

  deleteOneImage(img: ImageApiDto): void {
    if (!img?.id) return;

    this.deleting.add(img.id);
    this.error = null;

    this.articles.deleteImage(img.id).subscribe({
      next: () => {
        this.images = this.images.filter((x) => x.id !== img.id);
        this.deleting.delete(img.id);
      },
      error: () => {
        this.error = 'Errore durante la rimozione immagine.';
        this.deleting.delete(img.id);
      },
    });
  }

  save(): void {
    if (this.form.invalid) return;

    this.saving = true;
    this.error = null;

    const raw = this.form.getRawValue();
    const categoryId =
      raw.categoryId === '' || raw.categoryId == null ? null : Number(raw.categoryId);

    const payload = {
      title: raw.title,
      content: raw.content,
      categoryId,
    };

    // qui NON passi file: le immagini si gestiscono con uploadImage()
    this.articles.updateWriter(this.id, payload, null).subscribe({
      next: () => this.router.navigateByUrl('/writer/articles'),
      error: () => {
        this.error = 'Errore durante il salvataggio.';
        this.saving = false;
      },
    });
  }

  cancel(): void {
    this.router.navigateByUrl('/writer/articles');
  }
}