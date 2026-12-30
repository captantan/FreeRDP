/*
 * SPDX-License-Identifier: Apache-2.0
 *
 * captantan fork: the bookmark editor's credentials in one dialog (roadmap 7.2b).
 */

package com.freerdp.freerdpcore.captantan;

import android.app.Dialog;
import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatDialogFragment;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;
import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import com.freerdp.freerdpcore.R;
import com.freerdp.freerdpcore.domain.BookmarkEditStore;
import com.freerdp.freerdpcore.presentation.BookmarkViewModel;

/**
 * Upstream's editor opens a screen of its own for the credentials (CredentialsFragment), where
 * each of the three fields is a dialog of its own. The owner wanted them together: a tap on
 * "Credentials" on the editor's main screen opens this dialog instead, with user name, password
 * and domain.
 *
 * <ul>
 * <li>It reads and writes the same three keys of the editor's draft ({@code bookmark.username},
 * {@code bookmark.password}, {@code bookmark.domain}), which upstream's editor stores in the
 * bookmark on Save, exactly as the old screen did. Since 3.35.1 that draft is upstream's
 * in-memory BookmarkEditStore of the editor's BookmarkViewModel (it was the "TEMP" preferences
 * file before). OK writes what changed (a change makes the editor ask "save?" on Back, as
 * before); Cancel, Back and a tap outside write nothing.
 * <li>The password is masked, its eye icon shows it while the dialog is open (as the password
 * dialog of pull request 18), and it is never in the summary.
 * <li>A recreation (rotation, another display) keeps what was typed. It is kept in a ViewModel of
 * the dialog, in memory, not in the saved instance state: the fields' own state saving is off, as
 * upstream turns it off on its password fields since 3.35.1, so no field's text leaves the
 * process. A dialog that the system restores after the process was restarted has lost what was
 * typed, as the editor has lost its draft: it closes at once.
 * </ul>
 */
public final class CredentialsDialog extends AppCompatDialogFragment
{
	static final String KEY = "bookmark.credentials";
	private static final String USERNAME = "bookmark.username";
	private static final String PASSWORD = "bookmark.password";
	private static final String DOMAIN = "bookmark.domain";
	private static final String TAG = "captantan.credentials";

	/** What is typed in the dialog, kept over a recreation, in memory only. */
	public static final class Typed extends ViewModel
	{
		@Nullable String user; // null until the dialog first filled its fields
		@Nullable String password;
		@Nullable String domain;

		boolean filled()
		{
			return user != null;
		}

		@Override protected void onCleared()
		{
			user = null;
			password = null;
			domain = null;
		}
	}

	private Typed typed;
	@Nullable private EditText userField;
	@Nullable private EditText passwordField;
	@Nullable private EditText domainField;

	/** On the editor's main screen: "Credentials" opens this dialog, not upstream's screen. */
	static void hook(PreferenceFragmentCompat main)
	{
		final Preference entry = main.findPreference(KEY);
		if (entry == null)
			return;
		entry.setOnPreferenceClickListener(p -> {
			if (main.getChildFragmentManager().findFragmentByTag(TAG) != null)
				return true;
			new CredentialsDialog().show(main.getChildFragmentManager(), TAG);
			return true; // upstream's screen is not opened
		});
	}

	@Override public void onCreate(@Nullable Bundle savedInstanceState)
	{
		super.onCreate(savedInstanceState);
		typed = new ViewModelProvider(this).get(Typed.class);
		if (savedInstanceState != null && !typed.filled())
		{
			// Restored after the process was restarted: what was typed is gone, as is the
			// editor's draft. Close without showing anything; OK must not write empty fields.
			setShowsDialog(false);
			dismissAllowingStateLoss();
		}
	}

	@NonNull @Override public Dialog onCreateDialog(@Nullable Bundle savedInstanceState)
	{
		final Context context = requireContext();
		final View v = LayoutInflater.from(context).inflate(R.layout.captantan_credentials_dialog,
		                                                    null);
		final EditText user = v.findViewById(R.id.captantan_credentials_username);
		final EditText password = v.findViewById(R.id.captantan_credentials_password);
		final EditText domain = v.findViewById(R.id.captantan_credentials_domain);
		userField = user;
		passwordField = password;
		domainField = domain;
		// What is typed is kept in Typed, not in the saved instance state (see the class).
		user.setSaveEnabled(false);
		password.setSaveEnabled(false);
		domain.setSaveEnabled(false);
		// As upstream's password fields since 3.35.1 (no autofill is in the layout).
		password.setImeOptions(password.getImeOptions() |
		                       EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
		if (!typed.filled())
		{
			final BookmarkEditStore store = editStore();
			typed.user = store.getString(USERNAME, "");
			typed.password = store.getString(PASSWORD, "");
			typed.domain = store.getString(DOMAIN, "");
		}
		user.setText(typed.user);
		password.setText(typed.password);
		domain.setText(typed.domain);
		final Dialog dialog =
		    new MaterialAlertDialogBuilder(context)
		        .setTitle(R.string.settings_credentials)
		        .setView(v)
		        .setNegativeButton(android.R.string.cancel, null)
		        .setPositiveButton(android.R.string.ok,
		                           (d, w) -> save(user.getText().toString(),
		                                          password.getText().toString(),
		                                          domain.getText().toString()))
		        .create();
		// As the editor's other dialogs since pull request 18: only OK, Cancel or Back end it.
		dialog.setCanceledOnTouchOutside(false);
		return dialog;
	}

	@Override public void onSaveInstanceState(@NonNull Bundle outState)
	{
		super.onSaveInstanceState(outState);
		// Called before every recreation: keep what is typed for the next dialog, in memory.
		if (userField != null && passwordField != null && domainField != null)
		{
			typed.user = userField.getText().toString();
			typed.password = passwordField.getText().toString();
			typed.domain = domainField.getText().toString();
		}
	}

	@Override public void onDestroyView()
	{
		super.onDestroyView();
		userField = null;
		passwordField = null;
		domainField = null;
	}

	/** The editor's draft: upstream's in-memory store of the editor activity's BookmarkViewModel. */
	private BookmarkEditStore editStore()
	{
		return new ViewModelProvider(requireActivity()).get(BookmarkViewModel.class).getEditStore();
	}

	private void save(String user, String password, String domain)
	{
		final BookmarkEditStore store = editStore();
		// Unchanged values are no change: the editor's "save?" question is not asked for them.
		putIfChanged(store, USERNAME, user);
		putIfChanged(store, PASSWORD, password);
		putIfChanged(store, DOMAIN, domain);
		final Fragment parent = getParentFragment();
		if (parent instanceof PreferenceFragmentCompat)
		{
			final Preference entry = ((PreferenceFragmentCompat)parent).findPreference(KEY);
			if (entry != null)
				entry.setSummaryProvider(entry.getSummaryProvider()); // show the new user name
		}
	}

	private static void putIfChanged(BookmarkEditStore store, String key, String value)
	{
		if (!value.equals(store.getString(key, "")))
			store.putString(key, value);
	}
}
