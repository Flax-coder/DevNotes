import { Component, forwardRef, inject, Input } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ControlValueAccessor, NG_VALUE_ACCESSOR } from '@angular/forms';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Subject, debounceTime, distinctUntilChanged, of, switchMap, catchError } from 'rxjs';

import { TagsService } from '../../services/tags.service';
import { TagUsage } from '../../models/tag';
import { MAX_TAGS_PER_ARTICLE, normalizeTag } from '../../utils/tag';

let nextId = 0;

/**
 * Campo tag: i tag diventano chip, con i suggerimenti dei tag già esistenti.
 * Invio o virgola aggiungono il tag, Backspace sul campo vuoto toglie l'ultimo,
 * frecce su/giù scelgono un suggerimento, Esc chiude i suggerimenti.
 * È un controllo di form (formControlName) il cui valore è string[].
 */
@Component({
  selector: 'app-tag-input',
  standalone: true,
  imports: [CommonModule],
  providers: [{ provide: NG_VALUE_ACCESSOR, useExisting: forwardRef(() => TagInputComponent), multi: true }],
  templateUrl: './tag-input.component.html',
  styleUrl: './tag-input.component.css',
})
export class TagInputComponent implements ControlValueAccessor {
  private tagsService = inject(TagsService);

  /** id del campo di testo, per collegare la <label for="..."> della pagina. */
  @Input() inputId = `tag-input-${nextId++}`;

  readonly max = MAX_TAGS_PER_ARTICLE;

  /** Getter: inputId può arrivare dalla pagina dopo la creazione del componente. */
  get listboxId(): string {
    return `${this.inputId}-suggestions`;
  }

  tags: string[] = [];
  text = '';
  suggestions: TagUsage[] = [];
  activeIndex = -1;
  disabled = false;

  private query$ = new Subject<string>();
  private onChange: (value: string[]) => void = () => {};
  private onTouched: () => void = () => {};

  constructor() {
    this.query$
      .pipe(
        debounceTime(200),
        distinctUntilChanged(),
        switchMap((q) => (q ? this.tagsService.suggest(q).pipe(catchError(() => of([]))) : of([]))),
        takeUntilDestroyed()
      )
      .subscribe((list) => {
        // Non proporre tag già scelti
        this.suggestions = list.filter((s) => !this.tags.includes(s.name));
        this.activeIndex = -1;
      });
  }

  // --- ControlValueAccessor: il form legge e scrive string[] ---
  writeValue(value: string[] | null): void {
    this.tags = Array.isArray(value) ? [...value] : [];
  }
  registerOnChange(fn: (value: string[]) => void): void {
    this.onChange = fn;
  }
  registerOnTouched(fn: () => void): void {
    this.onTouched = fn;
  }
  setDisabledState(isDisabled: boolean): void {
    this.disabled = isDisabled;
  }

  get full(): boolean {
    return this.tags.length >= this.max;
  }

  onInput(value: string): void {
    // Una virgola scritta (o incollata) conferma i tag prima di lei
    if (value.includes(',')) {
      const parts = value.split(',');
      const rest = parts.pop() ?? '';
      parts.forEach((p) => this.add(p)); // add() svuota il campo...
      this.text = rest;                  // ...quindi il testo dopo l'ultima virgola va rimesso dopo
    } else {
      this.text = value;
    }
    this.query$.next(normalizeTag(this.text));
  }

  onKeydown(event: KeyboardEvent): void {
    switch (event.key) {
      case 'Enter':
        event.preventDefault(); // non inviare il form
        if (this.activeIndex >= 0) this.add(this.suggestions[this.activeIndex].name);
        else this.add(this.text);
        break;
      case 'Backspace':
        if (!this.text && this.tags.length) this.remove(this.tags[this.tags.length - 1]);
        break;
      case 'ArrowDown':
        if (this.suggestions.length) {
          event.preventDefault();
          this.activeIndex = (this.activeIndex + 1) % this.suggestions.length;
        }
        break;
      case 'ArrowUp':
        if (this.suggestions.length) {
          event.preventDefault();
          this.activeIndex = this.activeIndex <= 0 ? this.suggestions.length - 1 : this.activeIndex - 1;
        }
        break;
      case 'Escape':
        this.closeSuggestions();
        break;
    }
  }

  add(raw: string): void {
    const tag = normalizeTag(raw);
    if (tag && !this.tags.includes(tag) && !this.full) {
      this.tags = [...this.tags, tag];
      this.onChange(this.tags);
    }
    this.text = '';
    this.closeSuggestions();
  }

  remove(tag: string): void {
    this.tags = this.tags.filter((t) => t !== tag);
    this.onChange(this.tags);
    this.onTouched();
  }

  onBlur(): void {
    // Ciò che resta scritto al momento di uscire dal campo diventa un tag
    if (this.text.trim()) this.add(this.text);
    // Ritardo: lascia arrivare il click su un suggerimento prima di chiudere la lista
    setTimeout(() => this.closeSuggestions(), 150);
    this.onTouched();
  }

  private closeSuggestions(): void {
    this.suggestions = [];
    this.activeIndex = -1;
    this.query$.next('');
  }
}
