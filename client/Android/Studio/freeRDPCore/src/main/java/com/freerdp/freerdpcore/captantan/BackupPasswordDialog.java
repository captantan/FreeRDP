/*
 * SPDX-License-Identifier: Apache-2.0
 *
 * captantan fork: the password of a bookmark backup (upstream's backup, since 3.35.0).
 */

package com.freerdp.freerdpcore.captantan;

import android.app.Dialog;
import android.content.Context;
import android.content.DialogInterface;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatDialogFragment;
import androidx.core.os.BundleCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputLayout;

import com.freerdp.freerdpcore.R;
import com.freerdp.freerdpcore.presentation.BackupViewModel;
import com.freerdp.freerdpcore.security.BackupCrypto;

import java.util.Arrays;

/**
 * Asks for the password of a backup file and starts the export or the import. It takes the place
 * of upstream's dialog (ApplicationSettingsActivity.BackupFragment.showPasswordDialog, two marked
 * calls) and does the same with upstream's {@link BackupViewModel}; what differs:
 *
 * <ul>
 * <li>Material 3 text fields, as the fork's other password dialogs: the eye icon shows the
 * password, a mistake is said at its field.
 * <li>It comes back after a recreation (rotation, unfolding). Upstream's is lost then, and leaves
 * the empty file the picker made for an export.
 * <li>The password is not kept: the fields are out of the saved state (so they are empty after a
 * recreation), and it goes to the view model only. Nothing here is logged.
 * </ul>
 */
public final class BackupPasswordDialog extends AppCompatDialogFragment
{
	private static final String ARG_FILE = "file";
	private static final String ARG_EXPORT = "export";
	private static final String TAG = "captantan.backup_password";

	private EditText password;
	private EditText confirm;

	/** Asks twice, then writes all bookmarks to the file; a cancel deletes it if it is empty. */
	public static void forExport(Fragment screen, Uri file)
	{
		show(screen, file, true);
	}

	/** Asks once, then adds the bookmarks of the file. */
	public static void forImport(Fragment screen, Uri file)
	{
		show(screen, file, false);
	}

	private static void show(Fragment screen, Uri file, boolean export)
	{
		final BackupPasswordDialog dialog = new BackupPasswordDialog();
		final Bundle args = new Bundle();
		args.putParcelable(ARG_FILE, file);
		args.putBoolean(ARG_EXPORT, export);
		dialog.setArguments(args);
		dialog.show(screen.getChildFragmentManager(), TAG);
	}

	@NonNull @Override public Dialog onCreateDialog(@Nullable Bundle savedInstanceState)
	{
		final Context context = requireContext();
		final View v = LayoutInflater.from(context).inflate(
		    R.layout.captantan_backup_password_dialog, null);
		password = v.findViewById(R.id.captantan_backup_password);
		confirm = v.findViewById(R.id.captantan_backup_confirm);
		password.setSaveEnabled(false);
		confirm.setSaveEnabled(false);
		if (!isExport())
			v.findViewById(R.id.captantan_backup_confirm_layout).setVisibility(View.GONE);

		final Dialog dialog =
		    new MaterialAlertDialogBuilder(context)
		        .setTitle(R.string.dlg_title_backup_password)
		        .setMessage(getString(R.string.dlg_msg_backup_password,
		                              BackupCrypto.MIN_PASSWORD_LENGTH))
		        .setView(v)
		        .setNegativeButton(android.R.string.cancel, (d, w) -> d.cancel())
		        .setPositiveButton(android.R.string.ok, null) // onStart
		        .create();
		// As the editor's dialogs: only OK, Cancel or Back end it.
		dialog.setCanceledOnTouchOutside(false);
		return dialog;
	}

	@Override public void onStart()
	{
		super.onStart();
		// Set once the dialog is shown, so that a mistake does not close it.
		final AlertDialog dialog = (AlertDialog)getDialog();
		if (dialog != null)
			dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(v -> accept());
	}

	@Override public void onCancel(@NonNull DialogInterface dialog)
	{
		super.onCancel(dialog);
		if (isExport())
			viewModel().discardExportFile(file());
	}

	private void accept()
	{
		final char[] typed = text(password);
		final boolean tooShort = typed.length < BackupCrypto.MIN_PASSWORD_LENGTH;
		final char[] again = text(confirm);
		final boolean differs = isExport() && !tooShort && !Arrays.equals(typed, again);
		Arrays.fill(again, '\0');
		error(R.id.captantan_backup_password_layout,
		      tooShort ? getString(R.string.error_backup_password_too_short,
		                           BackupCrypto.MIN_PASSWORD_LENGTH)
		               : null);
		error(R.id.captantan_backup_confirm_layout,
		      differs ? getString(R.string.error_backup_password_mismatch) : null);
		if (tooShort || differs)
		{
			Arrays.fill(typed, '\0');
			return;
		}
		if (isExport())
			viewModel().exportBookmarks(typed, file());
		else
			viewModel().importBookmarks(typed, file());
		dismiss();
	}

	private void error(int layout, @Nullable String message)
	{
		final TextInputLayout field = requireDialog().findViewById(layout);
		field.setError(message);
	}

	private static char[] text(EditText field)
	{
		final Editable text = field.getText();
		final char[] chars = new char[text.length()];
		text.getChars(0, chars.length, chars, 0);
		return chars;
	}

	private boolean isExport()
	{
		return requireArguments().getBoolean(ARG_EXPORT);
	}

	private Uri file()
	{
		return BundleCompat.getParcelable(requireArguments(), ARG_FILE, Uri.class);
	}

	/** The one of upstream's screen, which shows the progress and the result. */
	private BackupViewModel viewModel()
	{
		return new ViewModelProvider(requireParentFragment()).get(BackupViewModel.class);
	}
}
