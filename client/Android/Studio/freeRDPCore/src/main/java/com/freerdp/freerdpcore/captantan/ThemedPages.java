/*
 * SPDX-License-Identifier: Apache-2.0
 *
 * captantan fork: the About, help and notices pages in the theme's colours (roadmap 7.2b).
 */

package com.freerdp.freerdpcore.captantan;

import android.content.Context;
import android.graphics.Bitmap;
import android.net.Uri;
import android.util.Log;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import androidx.annotation.AttrRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.color.MaterialColors;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * Upstream's About and help pages, and the fork's notices page, are HTML in the app's assets with
 * fixed light colours (white blocks, dark grey headings), which stayed light in dark mode. Without
 * editing them, each page gets a style sheet made from the theme's colours as it is loaded: the
 * page in the surface colour, text in its "on" colour, the dark heading bars as rounded secondary
 * containers, licence texts as rounded blocks that wrap, links in the primary colour, the system
 * font. So the pages follow light, dark and dynamic colour as the rest of the app does. Pictures
 * (the help pages' screenshots) are unchanged.
 *
 * <p>Hooks: {@code AboutActivity} styles the page it builds ({@link #style}) and both activities
 * call {@link #attach} on their web view, which styles every asset page opened from there (the
 * help pages, the notices).
 */
public final class ThemedPages
{
	private static final String TAG = "captantan.pages";
	private static final String ASSETS = "file:///android_asset/";

	private ThemedPages()
	{
	}

	/**
	 * Package 8.3 (the owner's choice: rewrite, do not drop): hook at the top of upstream's
	 * HelpActivity.populate. Opens the fork's help page, {@code <language>_captantan_help_page/help.html}
	 * for the app's language, else {@code captantan_help_page/help.html} (English), and returns
	 * true. Upstream's pages ({@code help_page/}) describe its floating toolbar, which the fork
	 * does not show; they stay in the assets unedited. False if the fork's page is missing (then
	 * upstream's code opens its own).
	 */
	public static boolean openHelp(Context context, WebView view)
	{
		final String language = Locale.getDefault().getLanguage().toLowerCase(Locale.ROOT);
		for (String dir : new String[] { language + "_captantan_help_page/", "captantan_help_page/" })
		{
			final String asset = dir + "help.html";
			try (InputStream in = context.getAssets().open(asset))
			{
				Log.i(TAG, "help: " + asset + " (language " + language + ")");
				view.loadUrl(ASSETS + asset);
				return true;
			}
			catch (IOException e)
			{
				// not in this language: the next
			}
		}
		Log.w(TAG, "help: the fork's help page is missing; upstream's is shown");
		return false;
	}

	/** The page's HTML with the theme's style sheet added (at the end of its head). */
	public static String style(Context context, String html)
	{
		final String sheet = "<style id=\"captantan-theme\">" + css(context) + "</style>";
		final int head = indexOfIgnoreCase(html, "</head>");
		if (head >= 0)
			return html.substring(0, head) + sheet + html.substring(head);
		return sheet + html; // a page without a head: the sheet still applies
	}

	/**
	 * Styles every asset page this web view opens from now on, and keeps what its own client did
	 * (upstream's: open asset links in the view, others outside).
	 */
	public static void attach(WebView view)
	{
		final WebViewClient own = view.getWebViewClient();
		view.setBackgroundColor(colour(view.getContext(),
		                               com.google.android.material.R.attr.colorSurface));
		view.setWebViewClient(new WebViewClient() {
			@Override
			public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest request)
			{
				return own.shouldOverrideUrlLoading(v, request);
			}

			@SuppressWarnings("deprecation") @Override
			public boolean shouldOverrideUrlLoading(WebView v, String url)
			{
				return own.shouldOverrideUrlLoading(v, url);
			}

			@Override public void onPageStarted(WebView v, String url, Bitmap favicon)
			{
				own.onPageStarted(v, url, favicon);
			}

			@Override public void onPageFinished(WebView v, String url)
			{
				own.onPageFinished(v, url);
			}

			@Nullable @Override
			public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest request)
			{
				final WebResourceResponse styled = styledAsset(v.getContext(), request.getUrl());
				return styled != null ? styled : own.shouldInterceptRequest(v, request);
			}
		});
	}

	@Nullable private static WebResourceResponse styledAsset(Context context, Uri url)
	{
		final String s = url.toString();
		if (!s.startsWith(ASSETS))
			return null;
		final String path = url.getPath();
		if (path == null || !path.toLowerCase(Locale.ROOT).endsWith(".html"))
			return null;
		final String asset = path.substring("/android_asset/".length());
		try (InputStream in = context.getAssets().open(asset))
		{
			final ByteArrayOutputStream out = new ByteArrayOutputStream();
			final byte[] buffer = new byte[8192];
			int n;
			while ((n = in.read(buffer)) > 0)
				out.write(buffer, 0, n);
			final String html = style(context, out.toString(StandardCharsets.UTF_8.name()));
			return new WebResourceResponse(
			    "text/html", "utf-8",
			    new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)));
		}
		catch (IOException e)
		{
			Log.w(TAG, "page " + asset + " not styled: " + e.getMessage());
			return null; // the web view loads it as it is
		}
	}

	@NonNull private static String css(Context c)
	{
		final String surface = hex(c, com.google.android.material.R.attr.colorSurface);
		final String on = hex(c, com.google.android.material.R.attr.colorOnSurface);
		final String onVariant = hex(c, com.google.android.material.R.attr.colorOnSurfaceVariant);
		final String container = hex(c, com.google.android.material.R.attr.colorSurfaceContainer);
		final String heading = hex(c, com.google.android.material.R.attr.colorSecondaryContainer);
		final String onHeading =
		    hex(c, com.google.android.material.R.attr.colorOnSecondaryContainer);
		final String primary = hex(c, androidx.appcompat.R.attr.colorPrimary);
		final String outline = hex(c, com.google.android.material.R.attr.colorOutlineVariant);
		// upstream's dark heading bars: style="background: #353639", the help pages' #header
		final String bars = "div[style*=\"353639\"],#header,#introduction_headline,#headline,"
		                    + "div[id^=\"Section\"]";
		return ":root{color-scheme:" + (ConnectionRows.isNight(c) ? "dark" : "light") + "}"
		    + "html,body{background:" + surface + " !important;color:" + on + " !important;"
		    + "margin:0;font:16px/1.5 sans-serif !important}"
		    + "body{padding:8px 16px 24px !important}"
		    + "*{background-color:transparent !important;background-image:none !important;"
		    + "color:inherit !important;font-family:sans-serif !important;border-color:" + outline
		    + " !important;text-shadow:none !important;box-shadow:none !important}"
		    + "font{color:inherit !important}"
		    + "p,td p,h1,h2,h3,h4{text-align:start !important;line-height:1.4 !important}"
		    + "h1,h2,h3,h4{font-weight:500 !important}"
		    + "a,a *{color:" + primary + " !important}"
		    + bars + "{background-color:" + heading + " !important;color:" + onHeading
		    + " !important;border-radius:16px;margin:16px 0 8px !important;padding:4px 16px"
		    + " !important}"
		    + bars.replace(",", " *,") + " *{color:" + onHeading + " !important}"
		    + "pre{background-color:" + container + " !important;color:" + onVariant
		    + " !important;border-radius:12px;padding:12px !important;white-space:pre-wrap;"
		    + "word-break:break-word;font:13px/1.45 monospace !important}"
		    + "img{max-width:100%;height:auto}";
	}

	private static String hex(Context c, @AttrRes int attr)
	{
		return String.format(Locale.ROOT, "#%06X", colour(c, attr) & 0xFFFFFF);
	}

	private static int colour(Context c, @AttrRes int attr)
	{
		return MaterialColors.getColor(c, attr, 0xFF808080);
	}

	private static int indexOfIgnoreCase(String s, String what)
	{
		return s.toLowerCase(Locale.ROOT).indexOf(what);
	}
}
