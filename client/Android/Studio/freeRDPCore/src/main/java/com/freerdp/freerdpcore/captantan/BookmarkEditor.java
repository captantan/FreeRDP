// SPDX-License-Identifier: Apache-2.0
//
// captantan fork: fixes to upstream's bookmark editor (presentation/BookmarkActivity.java), hooked
// in with one marked line in its onCreate and one in its Save handler.
//
// - Passwords are masked. res/xml/credentials_settings.xml and gateway_settings.xml set
//   android:inputType="textPassword" on an AndroidX EditTextPreference, which AndroidX ignores (the
//   dialog's EditText takes no attributes from the preference), so the password was typed and shown
//   in plain text. Every password preference gets a password EditText in a Material text field
//   (res/layout/captantan_password_dialog.xml) whose eye icon shows the password while the dialog
//   is open, and a summary that only says whether a password is set. Each opening starts hidden.
//   Since 3.35.1 upstream's fragments set a listener of their own on these preferences
//   (BookmarkActivity.EditorFragment.configurePasswordPreference); ours, set later, replaces it and
//   does what it does except setSingleLine(true), which puts a single-line transformation in place
//   of the password one and would show the password (the layout has maxLines="1").
// - A text dialog is not cancelled by a tap outside it. With an editor dialog open, the toolbar's
//   Save button is still visible above the scrim; tapping it cancelled the dialog, dropping what was
//   typed, and did not save. The next tap on Save saved the bookmark without the edit. Now a tap
//   outside does nothing: the dialog ends with OK or Cancel (or Back, which cancels).
// - Save on an incomplete bookmark no longer offers to discard it. Upstream showed "Cancel without
//   saving?" whose most prominent button, "Cancel", closed the editor and dropped every change.
//   Save now only says what is missing and leaves the editor open; Back keeps upstream's question.
// - (7.2b) Save is the word "Save" in the top bar, not a floppy-disk icon.
// - (7.2b) "Credentials" opens one dialog with the three fields (captantan/CredentialsDialog)
//   instead of upstream's screen with a dialog per field.

package com.freerdp.freerdpcore.captantan;

import android.app.Dialog;
import android.content.Context;
import android.os.Bundle;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.inputmethod.EditorInfo;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.MenuProvider;
import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;
import androidx.fragment.app.FragmentManager;
import androidx.preference.EditTextPreference;
import androidx.preference.EditTextPreferenceDialogFragmentCompat;
import androidx.preference.PreferenceFragmentCompat;

import com.freerdp.freerdpcore.R;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

public final class BookmarkEditor
{
	/** Every password preference of the bookmark editor's screens (res/xml). */
	private static final String[] PASSWORD_KEYS = { "bookmark.password", "bookmark.gateway_password" };

	private BookmarkEditor()
	{
	}

	/** Installs the fixes on the editor activity; call once from its onCreate. */
	public static void install(FragmentActivity activity)
	{
		activity.getSupportFragmentManager().registerFragmentLifecycleCallbacks(new Callbacks(),
		                                                                        true);
		activity.addMenuProvider(SAVE_AS_TEXT, activity);
	}

	/**
	 * 7.2b: upstream's Save is a floppy-disk icon; a Material top app bar names such an action in
	 * words. The item, its id and its handler are upstream's.
	 */
	private static final MenuProvider SAVE_AS_TEXT = new MenuProvider() {
		@Override public void onCreateMenu(@NonNull Menu menu, @NonNull MenuInflater inflater)
		{
		}

		@Override public void onPrepareMenu(@NonNull Menu menu)
		{
			final MenuItem save = menu.findItem(R.id.action_save);
			if (save != null)
			{
				save.setIcon(null);
				save.setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS |
				                     MenuItem.SHOW_AS_ACTION_WITH_TEXT);
			}
		}

		@Override public boolean onMenuItemSelected(@NonNull MenuItem item)
		{
			return false;
		}
	};

	/** Save was pressed but the bookmark lacks a label, host or port: say so, keep editing. */
	public static void showIncomplete(Context context)
	{
		new MaterialAlertDialogBuilder(context)
		    .setTitle(R.string.captantan_bookmark_incomplete_title)
		    .setMessage(R.string.captantan_bookmark_incomplete_msg)
		    .setPositiveButton(android.R.string.ok, null)
		    .show();
	}

	static void maskPasswords(PreferenceFragmentCompat fragment)
	{
		for (String key : PASSWORD_KEYS)
		{
			EditTextPreference pref = fragment.findPreference(key);
			if (pref == null)
				continue;
			pref.setDialogLayoutResource(R.layout.captantan_password_dialog);
			pref.setOnBindEditTextListener(editText -> {
				editText.setInputType(InputType.TYPE_CLASS_TEXT |
				                      InputType.TYPE_TEXT_VARIATION_PASSWORD);
				// As upstream's configurePasswordPreference (3.35.1): the field's text is not in
				// the saved instance state, no autofill, no learning by the keyboard.
				editText.setSaveEnabled(false);
				editText.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
				editText.setImeOptions(editText.getImeOptions() |
				                       EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
				editText.setSelection(editText.length());
			});
			pref.setSummaryProvider(p -> {
				String text = ((EditTextPreference)p).getText();
				return p.getContext().getString(TextUtils.isEmpty(text)
				                                    ? R.string.settings_password_empty
				                                    : R.string.settings_password_present);
			});
		}
	}

	private static final class Callbacks extends FragmentManager.FragmentLifecycleCallbacks
	{
		/*
		 * When the view is made, not when the fragment is created: the system restores the
		 * editor's fragments (after a rotation, a resize or a process restart) and creates them
		 * inside the activity's super.onCreate, before install() registers this
		 * (FragmentActivity.onCreate -> dispatchCreate, androidx.fragment 1.5.4), and a screen on
		 * the back stack is not created again when Back returns to it. Its view is made every time
		 * it is shown, after install() and before a dialog of it is built. The screen is inflated in
		 * Fragment.onCreate, so it is there; the hooks can be applied more than once.
		 */
		@Override
		public void onFragmentViewCreated(@NonNull FragmentManager fm, @NonNull Fragment f,
		                                  @NonNull View v, @Nullable Bundle savedInstanceState)
		{
			if (f instanceof PreferenceFragmentCompat)
			{
				maskPasswords((PreferenceFragmentCompat)f);
				CredentialsDialog.hook((PreferenceFragmentCompat)f); // 7.2b: one dialog
			}
		}

		@Override public void onFragmentStarted(@NonNull FragmentManager fm, @NonNull Fragment f)
		{
			if (!(f instanceof EditTextPreferenceDialogFragmentCompat))
				return;
			Dialog dialog = ((DialogFragment)f).getDialog();
			if (dialog != null)
				dialog.setCanceledOnTouchOutside(false);
		}
	}
}
