import { Component, OnInit, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { toAppError } from '../../../core/error/error.interceptor';
import { createListLoader } from '../../../core/state/load-state';
import { StatusChipComponent } from '../../../shared/ui/status-chip.component';
import { ViewStateComponent } from '../../../shared/ui/view-state.component';
import { Membership, MemberService } from './member.service';

const ROLE_LABELS: Record<string, string> = {
  gym_admin: 'Gym admin',
  trainer: 'Trainer',
  nutritionist: 'Nutritionist',
};

/** Gym settings: staff list and invite form (board: web-gym-settings). Gym admins only. */
@Component({
  selector: 'app-members-page',
  standalone: true,
  imports: [ReactiveFormsModule, StatusChipComponent, ViewStateComponent],
  template: `
    <nav aria-label="Breadcrumb" class="crumb">Home / Gym settings</nav>
    <div class="head">
      <h1>Gym settings</h1>
      <button type="button" class="primary" data-testid="invite" (click)="showForm.set(true)">
        Invite member
      </button>
    </div>

    <app-view-state
      [state]="loader.state()"
      emptyMessage="No staff yet."
      emptyActionLabel="Invite member"
      (emptyAction)="showForm.set(true)"
      (retry)="loader.load()"
    >
      <table>
        <thead>
          <tr>
            <th scope="col">Name</th>
            <th scope="col">Role</th>
            <th scope="col">Status</th>
            <th scope="col"><span class="sr">Actions</span></th>
          </tr>
        </thead>
        <tbody>
          @for (member of members(); track member.id) {
            <tr data-testid="member-row">
              <td>
                <strong>{{ member.user?.full_name }}</strong>
                <div class="hint">{{ member.user?.email }}</div>
              </td>
              <td>{{ roleLabel(member.role) }}</td>
              <td><app-status-chip [kind]="chipKind(member)" [label]="statusLabel(member)" /></td>
              <td>
                @if (member.status !== 'ended') {
                  <button type="button" data-testid="deactivate" (click)="deactivate(member)">
                    Deactivate<span class="sr"> {{ member.user?.full_name }}</span>
                  </button>
                }
              </td>
            </tr>
          }
        </tbody>
      </table>
    </app-view-state>

    @if (notice()) {
      <p role="status" class="ok" data-testid="notice">{{ notice() }}</p>
    }
    @if (actionProblem()) {
      <p role="alert" class="error" data-testid="action-problem">{{ actionProblem() }}</p>
    }

    @if (showForm()) {
      <form [formGroup]="form" (ngSubmit)="submit()" class="card" aria-labelledby="invite-title">
        <h2 id="invite-title">Invite a member</h2>
        <label>Full name <input formControlName="full_name" autocomplete="off" /></label>
        @if (invalid('full_name')) {
          <span class="error" role="alert">Enter their name.</span>
        }
        <label>Email <input formControlName="email" type="email" autocomplete="off" /></label>
        @if (invalid('email')) {
          <span class="error" role="alert">Enter a valid email.</span>
        }
        <label>
          Role
          <select formControlName="role">
            <option value="trainer">Trainer</option>
            <option value="nutritionist">Nutritionist</option>
            <option value="gym_admin">Gym admin</option>
          </select>
        </label>
        @if (problem()) {
          <p class="error" role="alert" data-testid="problem">{{ problem() }}</p>
        }
        <div class="actions">
          <button type="submit" class="primary" [disabled]="saving()">Send invitation</button>
          <button type="button" (click)="cancel()">Cancel</button>
        </div>
      </form>
    }
  `,
  styles: `
    .crumb {
      font: var(--text-footnote);
      color: var(--color-secondary);
    }
    .head {
      display: flex;
      justify-content: space-between;
      align-items: flex-end;
    }
    h1 {
      font: var(--text-large-title);
      color: var(--color-label);
      margin: 4px 0 8px;
    }
    table {
      width: 100%;
      border-collapse: collapse;
      background: var(--color-card);
      border-radius: var(--radius-card);
    }
    th {
      text-align: left;
      padding: 8px;
      font: var(--text-footnote);
      color: var(--color-secondary);
    }
    td {
      padding: 12px 8px;
      border-top: 1px solid var(--color-separator);
      font: var(--text-subhead);
    }
    .hint {
      font: var(--text-footnote);
      color: var(--color-secondary);
    }
    .sr {
      position: absolute;
      width: 1px;
      height: 1px;
      overflow: hidden;
      clip: rect(0 0 0 0);
    }
    .card {
      display: flex;
      flex-direction: column;
      gap: 12px;
      max-width: 520px;
      margin-top: 20px;
      padding: 16px;
      background: var(--color-card);
      border-radius: var(--radius-card);
    }
    label {
      display: flex;
      flex-direction: column;
      gap: 4px;
      font: var(--text-subhead);
      font-weight: 600;
    }
    input,
    select {
      min-height: 44px;
      padding: 0 12px;
      border: 1px solid var(--color-separator);
      border-radius: var(--radius-row);
      font: var(--text-body);
      background: #fff;
    }
    .error {
      font: var(--text-footnote);
      color: #b3261e;
      margin: 0;
    }
    .ok {
      font: var(--text-footnote);
      color: #17692f;
    }
    .actions {
      display: flex;
      gap: 12px;
    }
    button {
      min-height: 44px;
      min-width: 44px;
      padding: 0 18px;
      border-radius: var(--radius-row);
      border: 1px solid var(--color-separator);
      background: #fff;
      font: var(--text-subhead);
      cursor: pointer;
    }
    button.primary {
      background: var(--color-accent);
      color: #fff;
      border: 0;
      font: var(--text-headline);
    }
    button:focus-visible,
    input:focus-visible,
    select:focus-visible {
      outline: 2px solid var(--color-accent);
      outline-offset: 2px;
    }
  `,
})
export class MembersPageComponent implements OnInit {
  private readonly service = inject(MemberService);
  private readonly fb = inject(FormBuilder).nonNullable;

  readonly loader = createListLoader(() => this.service.list());
  readonly showForm = signal(false);
  readonly saving = signal(false);
  readonly problem = signal('');
  readonly notice = signal('');
  readonly actionProblem = signal('');

  readonly form = this.fb.group({
    full_name: ['', [Validators.required, Validators.pattern(/\S/)]],
    email: ['', [Validators.required, Validators.email]],
    role: ['trainer', Validators.required],
  });

  ngOnInit(): void {
    this.loader.load();
  }

  members(): Membership[] {
    const state = this.loader.state();
    return state.status === 'success' ? state.data : [];
  }

  roleLabel(role: string): string {
    return ROLE_LABELS[role] ?? role;
  }

  statusLabel(member: Membership): string {
    return member.status.charAt(0).toUpperCase() + member.status.slice(1);
  }

  chipKind(member: Membership): 'on-track' | 'info' | 'attention' {
    if (member.status === 'active') return 'on-track';
    return member.status === 'invited' ? 'info' : 'attention';
  }

  invalid(name: 'full_name' | 'email'): boolean {
    const control = this.form.controls[name];
    return control.invalid && (control.touched || control.dirty);
  }

  cancel(): void {
    this.showForm.set(false);
    this.problem.set('');
    this.form.reset({ full_name: '', email: '', role: 'trainer' });
  }

  submit(): void {
    this.form.markAllAsTouched();
    if (this.form.invalid) return;
    this.saving.set(true);
    this.problem.set('');
    const value = this.form.getRawValue();
    this.service
      .invite({
        role: value.role as 'trainer',
        email: value.email.trim(),
        full_name: value.full_name.trim(),
      })
      .subscribe({
        next: (member) => {
          this.saving.set(false);
          this.notice.set(`Invitation sent to ${member.user?.email ?? value.email}.`);
          this.cancel();
          this.loader.load();
        },
        error: (error: unknown) => {
          this.saving.set(false);
          const failure = toAppError(error);
          this.problem.set(
            failure.kind === 'conflict'
              ? 'This person is already a member. Edit their role instead.'
              : failure.message,
          );
        },
      });
  }

  deactivate(member: Membership): void {
    this.actionProblem.set('');
    this.service.update(member.id, { status: 'ended' }).subscribe({
      next: () => {
        this.notice.set(`${member.user?.full_name ?? 'The member'} no longer has access.`);
        this.loader.load();
      },
      error: (error: unknown) => this.actionProblem.set(toAppError(error).message),
    });
  }
}
