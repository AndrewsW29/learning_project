import { MatDialog } from '@angular/material/dialog';
import { firstValueFrom } from 'rxjs';
import { ConfirmDialogComponent } from './confirm-dialog.component';

/** Opens the destructive confirmation; resolves true only when the user confirms. */
export async function confirmDelete(dialog: MatDialog, title: string, message: string): Promise<boolean> {
  const ref = dialog.open(ConfirmDialogComponent, { data: { title, message }, autoFocus: 'dialog' });
  return (await firstValueFrom(ref.afterClosed())) === true;
}
