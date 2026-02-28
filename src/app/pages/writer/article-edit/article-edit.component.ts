import { CommonModule } from '@angular/common';
import { Component } from '@angular/core';
import { FormBuilder, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterModule } from '@angular/router';

import { ArticlesService } from '../../../services/articles.service';
import { CategoryDto } from '../../../models/category.dto';
import { ImageApiDto } from '../../../models/image-api';
import { forkJoin } from 'rxjs';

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

  // ✅ multi-upload
  newFiles: File[] = [];

  form: FormGroup;

  private initialValueJson = '';
  imagesDirty = false;

  constructor(
    private fb: FormBuilder,
    private route: ActivatedRoute,
    private router: Router,
    private articles: ArticlesService
  ) {
    this.form = this.fb.group({
      title: ['', [Validators.required, Validators.maxLength(160)]],
      subtitle: ['', [Validators.required]],
      content: ['', [Validators.required]],
      categoryId: [null as number | null, [Validators.required]],
    });
  }

  ngOnInit(): void {
    this.id = Number(this.route.snapshot.paramMap.get('id'));
    this.loading = true;
    this.error = null;

    forkJoin({
      cats: this.articles.getCategories(),
      art: this.articles.getWriterArticleById(this.id),
    }).subscribe({
      next: ({ cats, art }) => {
        const categories = cats ?? [];
        this.categories = categories;

        const catId =
          art?.categoryName
            ? (categories.find(c => c.name === art.categoryName)?.id ?? null)
            : null;

        this.form.patchValue({
          title: art?.title ?? '',
          subtitle: art?.subtitle ?? '',
          content: art?.body ?? '',
          categoryId: catId,
        });

        this.form.markAsPristine();
        this.initialValueJson = JSON.stringify(this.form.getRawValue());
        this.imagesDirty = false;

        this.refreshImages();
        this.loading = false;
      },
    });
  }

  // -----------------------------
  // IMMAGINI
  // -----------------------------
  refreshImages(): void {
    this.articles.getImages(this.id).subscribe({
      next: (imgs) => (this.images = (imgs ?? []).filter(Boolean)),
      error: (err) => {
        // se endpoint protetto o non autorizzato, non rompere la pagina
        if (err?.status === 401 || err?.status === 403) {
          this.images = [];
          return;
        }
        this.images = [];
        this.error = 'Errore nel caricamento immagini.';
      },
    });
  }

  // ✅ selezione MULTIPLA (input multiple)
  onNewFilesChange(ev: Event): void {
    const input = ev.target as HTMLInputElement;

    if (!input.files) {
      this.newFiles = [];
      this.imagesDirty = false; // ✅
      return;
    }

    const files = Array.from(input.files);

    const MAX_MB = 5;
    const MAX_BYTES = MAX_MB * 1024 * 1024;

    this.newFiles = files.filter(f => f.size <= MAX_BYTES);

    if (this.newFiles.length !== files.length) {
      this.error = `Alcuni file superano ${MAX_MB}MB e sono stati scartati.`;
    } else {
      this.error = null;
    }

    // ✅ se ho almeno 1 file valido, abilito il "Salva"
    this.imagesDirty = this.newFiles.length > 0;

    // (opzionale ma consigliato) permette di riselezionare gli stessi file
    input.value = '';
  }

  // ✅ upload di TUTTE le immagini selezionate
  uploadNewImages(): void {
    if (!this.newFiles.length) return;

    this.uploading = true;
    this.error = null;

    this.articles.uploadImages(this.id, this.newFiles).subscribe({
      next: () => {
        this.newFiles = [];
        this.uploading = false;
        this.refreshImages();
      },
      error: () => {
        this.error = 'Errore durante il caricamento immagini.';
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
        // rimuove dalla lista locale
        this.images = this.images.filter(x => x.id !== img.id);

        // sblocca il pulsante delete
        this.deleting.delete(img.id);

        // ✅ abilita il pulsante "Salva modifiche"
        this.imagesDirty = true;
      },

      error: () => {
        this.error = 'Errore durante la rimozione immagine.';
        this.deleting.delete(img.id);
      }
    });
  }

  // -----------------------------
  // SALVATAGGIO ARTICOLO
  // -----------------------------
  save(): void {
    if (this.form.invalid) return;

    this.saving = true;
    this.error = null;

    const raw = this.form.getRawValue();
    const categoryId =
      raw.categoryId === '' || raw.categoryId == null ? null : Number(raw.categoryId);

    const payload = {
      title: raw.title,
      subtitle: raw.subtitle,
      body: raw.content ?? '',
      categoryId,
    };

    // qui NON passi file: le immagini sono gestite da uploadNewImages()
    this.articles.updateWriter(this.id, payload).subscribe({
      next: () => {
        this.saving = false;
        this.router.navigateByUrl('/writer/articles')
      },
      error: () => {
        this.error = 'Errore durante il salvataggio.';
        this.saving = false;
      },
    });
  }

  cancel(): void {
    this.router.navigateByUrl('/writer/articles');
  }

  canSave(): boolean {
    const now = JSON.stringify(this.form.getRawValue());
    const formDirty = now !== this.initialValueJson;

    console.log('invalid?', this.form.invalid, this.form.errors, this.form.get('categoryId')?.errors, {
      now,
      initial: this.initialValueJson,
      imagesDirty: this.imagesDirty,
      formDirty
    });

    if (this.saving) return false;
    if (this.form.invalid) return false;

    return formDirty || this.imagesDirty;
  }
}