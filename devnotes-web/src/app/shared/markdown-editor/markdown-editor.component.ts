import { Component, ElementRef, forwardRef, Input, ViewChild } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ControlValueAccessor, NG_VALUE_ACCESSOR } from '@angular/forms';
import { MarkdownComponent } from '../markdown/markdown.component';
import { EmojiPickerComponent } from '../emoji-picker/emoji-picker.component';
import { insertAtCursor } from '../emoji-picker/emoji-data';

let nextId = 0;

/**
 * Editor Markdown con schede "Scrivi" / "Anteprima" (come GitHub).
 * È un controllo di form (formControlName) il cui valore è il testo Markdown.
 */
@Component({
  selector: 'app-markdown-editor',
  standalone: true,
  imports: [CommonModule, MarkdownComponent, EmojiPickerComponent],
  providers: [{ provide: NG_VALUE_ACCESSOR, useExisting: forwardRef(() => MarkdownEditorComponent), multi: true }],
  templateUrl: './markdown-editor.component.html',
  styleUrl: './markdown-editor.component.css',
})
export class MarkdownEditorComponent implements ControlValueAccessor {
  /** id della textarea, per collegare la <label for="..."> della pagina. */
  @Input() inputId = `md-editor-${nextId++}`;
  @Input() rows = 14;
  @Input() placeholder = 'Scrivi qui… (Markdown supportato)';
  /** Bordo rosso quando il form segnala il campo come non valido. */
  @Input() invalid = false;

  tab: 'write' | 'preview' = 'write';
  value = '';
  disabled = false;
  showHelp = false;

  @ViewChild('ta') private textarea?: ElementRef<HTMLTextAreaElement>;

  private onChange: (value: string) => void = () => {};
  private onTouched: () => void = () => {};

  writeValue(value: string | null): void {
    this.value = value ?? '';
  }
  registerOnChange(fn: (value: string) => void): void {
    this.onChange = fn;
  }
  registerOnTouched(fn: () => void): void {
    this.onTouched = fn;
  }
  setDisabledState(isDisabled: boolean): void {
    this.disabled = isDisabled;
  }

  onInput(value: string): void {
    this.value = value;
    this.onChange(value);
  }

  /** Emoji dal selettore: va nel punto del cursore (l'evento input aggiorna il valore del form). */
  insertEmoji(emoji: string): void {
    const el = this.textarea?.nativeElement;
    if (el) insertAtCursor(el, emoji);
  }

  onBlur(): void {
    this.onTouched();
  }
}
