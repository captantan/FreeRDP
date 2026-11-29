/*
 * SPDX-License-Identifier: Apache-2.0
 *
 * captantan fork: the bookmark editor's credentials in one dialog (roadmap 7.2b).
 */

package com.freerdp.freerdpcore.captantan;

import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatDialogFragment;
import androidx.fragment.app.Fragment;
import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import com.freerdp.freerdpcore.R;

/**
 * Upstream's editor opens a screen of its own for the credentials (CredentialsFragment), where
 * each of the three fields is a dialog of its own. The owner wanted them together: a tap on
 * "Credentials" on the editor's main screen opens this dialog instead, with user name, password
 * and domain.
 *
 * <ul>
 * <li>It reads and writes the same three keys of the editor's working preferences
 * ({@code bookmark.username}, {@code bookmark.password}, {@code bookmark.domain}), which upstream's
 * editor stores in the bookmark on Save, exactly as the old screen did. OK writes what changed
 * (a change makes the editor ask "save?" on Back, as before); Cancel, Back and a tap outside write
 * nothing.
 * <li>The password is masked, its eye icon shows it while the dialog is open (as the password
 * dialog of pull request 18), and it is never in the summary.
 * <li>A recreation (rotation, another display) keeps what was typed.
 * </ul>
 */
public final class CredentialsDialog extends AppCompatDialogFragment
{
	static final String KEY = "bookmark.credentials";
	private static final String USERNAME = "bookmark.username";
	private static final String PASSWORD = "bookmark.password";
	private static final String DOMAIN = "bookmark.domain";
	private static final String ARG_PREFS = "prefs";
	private static final String TAG = "captantan.credentials";

	/** On the editor's main screen: "Credentials" opens this dialog, not upstream's screen. */
	static void hook(PreferenceFragmentCompat main)
	{
		final Preference entry = main.findPreference(KEY);
		if (entry == null)
			return;
		entry.setOnPreferenceClickListener(p -> {
			if (main.getChildFragmentManager().findFragmentByTag(TAG) != null)
				return true;
			final CredentialsDialog dialog = new CredentialsDialog();
			final Bundle args = new Bundle();
			args.putString(ARG_PREFS, main.getPreferenceManager().getSharedPreferencesName());
			dialog.setArguments(args);
			dialog.show(main.getChildFragmentManager(), TAG);
			return true; // upstream's screen is not opened
		});
	}

	@NonNull @Override public Dialog onCreateDialog(@Nullable Bundle savedInstanceState)
	{
		final Context context = requireContext();
		final SharedPreferences prefs = prefs();
		final View v = LayoutInflater.from(context).inflate(R.layout.captantan_credentials_dialog,
		                                                    null);
		final EditText user = v.findViewById(R.id.captantan_credentials_username);
		final EditText password = v.findViewById(R.id.captantan_credentials_password);
		final EditText domain = v.findViewById(R.id.captantan_credentials_domain);
		if (savedInstanceState == null && prefs != null)
		{
			// Later, the views' own saved state keeps what was typed.
			user.setText(prefs.getString(USERNAME, ""));
			password.setText(prefs.getString(PASSWORD, ""));
			domain.setText(prefs.getString(DOMAIN, ""));
		}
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

	@Nullable private SharedPreferences prefs()
	{
		final String name = (getArguments() != null) ? getArguments().getString(ARG_PREFS) : null;
		return (name != null) ? requireContext().getSharedPreferences(name, Context.MODE_PRIVATE)
		                      : null;
	}

	private void save(String user, String password, String domain)
	{
		final SharedPreferences prefs = prefs();
		if (prefs == null)
			return;
		// Unchanged values are no change: the editor's "save?" question is not asked for them.
		prefs.edit()
		    .putString(USERNAME, user)
		    .putString(PASSWORD, password)
		    .putString(DOMAIN, domain)
		    .apply();
		final Fragment parent = getParentFragment();
		if (parent instanceof PreferenceFragmentCompat)
		{
			final Preference entry = ((PreferenceFragmentCompat)parent).findPreference(KEY);
			if (entry != null)
				entry.setSummaryProvider(entry.getSummaryProvider()); // show the new user name
		}
	}
}
