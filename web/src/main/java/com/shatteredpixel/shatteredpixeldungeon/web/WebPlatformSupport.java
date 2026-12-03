/*
 * Pixel Dungeon
 * Copyright (C) 2012-2015 Oleg Dolya
 *
 * Shattered Pixel Dungeon
 * Copyright (C) 2014-2026 Evan Debenham
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>
 */

package com.shatteredpixel.shatteredpixeldungeon.web;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.g2d.PixmapPacker;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator;
import com.watabou.utils.PlatformSupport;

import java.util.HashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class WebPlatformSupport extends PlatformSupport {

	@Override
	public void updateDisplaySize() {
		//the canvas always fills the browser window, nothing to remember
	}

	@Override
	public boolean supportsFullScreen() {
		//browsers only allow fullscreen from a user gesture, which the game's settings toggle isn't
		return false;
	}

	@Override
	public void updateSystemUI() {
		//no system UI to manage in a browser
	}

	@Override
	public boolean connectedToUnmeteredNetwork() {
		return true;
	}

	@Override
	public boolean supportsVibration() {
		return false;
	}

	/* FONT SUPPORT */

	//custom pixel font, for use with Latin and Cyrillic languages
	private static FreeTypeFontGenerator pixelFontGenerator;
	//smooth font (droid sans / noto sans), for asian and arabic fonts
	private static FreeTypeFontGenerator smoothFontGenerator;

	@Override
	public void setupFontGenerators(int pageSize, boolean systemfont) {
		if (fonts != null && this.pageSize == pageSize && this.systemfont == systemfont){
			return;
		}
		this.pageSize = pageSize;
		this.systemfont = systemfont;

		resetGenerators(false);
		fonts = new HashMap<>();

		if (systemfont) {
			pixelFontGenerator = smoothFontGenerator = new FreeTypeFontGenerator(Gdx.files.internal("fonts/droid_sans.ttf"));
		} else {
			pixelFontGenerator = new FreeTypeFontGenerator(Gdx.files.internal("fonts/pixel_font.ttf"));
			smoothFontGenerator = new FreeTypeFontGenerator(Gdx.files.internal("fonts/droid_sans.ttf"));
		}

		fonts.put(pixelFontGenerator, new HashMap<>());
		fonts.put(smoothFontGenerator, new HashMap<>());

		packer = new PixmapPacker(pageSize, pageSize, Pixmap.Format.RGBA8888, 1, false);
	}

	//Unicode ranges written out explicitly: the browser runtime's regex engine has no \p{InBlock} support.
	// Hangul syllables, CJK ideographs, CJK punctuation, half/full width forms, hiragana, katakana, arabic
	private static final String SMOOTH_RANGES = "가-힯一-鿿　-〿＀-￯぀-ゟ゠-ヿ؀-ۿﹰ-﻿";
	private static final String SPLIT_RANGES = "぀-ゟ゠-ヿ一-鿿　-〿";

	private static Matcher smoothMatcher = Pattern.compile("[" + SMOOTH_RANGES + "]").matcher("");

	@Override
	protected FreeTypeFontGenerator getGeneratorForString( String input ){
		if (smoothMatcher.reset(input).find()){
			return smoothFontGenerator;
		} else {
			return pixelFontGenerator;
		}
	}

	//splits on:
	// newline for layout
	// chinese/japanese for font choice
	// '('/')' for font choice and layout in Arabic
	// '_'/'**' for highlighting
	private Pattern regularsplitter = Pattern.compile(
			"(?<=\n)|(?=\n)|(?<=_)|(?=_)|(?<=\\*\\*)|(?=\\*\\*)|" +
					"(?<=\\))|(?=\\))|(?<=\\()|(?=\\()|" +
					"(?<=[" + SPLIT_RANGES + "])|(?=[" + SPLIT_RANGES + "])");

	//additionally splits on spaces, so that each word can be laid out individually
	private Pattern regularsplitterMultiline = Pattern.compile(
			"(?<= )|(?= )|(?<=\n)|(?=\n)|(?<=_)|(?=_)|(?<=\\*\\*)|(?=\\*\\*)|" +
					"(?<=\\))|(?=\\))|(?<=\\()|(?=\\()|" +
					"(?<=[" + SPLIT_RANGES + "])|(?=[" + SPLIT_RANGES + "])");

	@Override
	public String[] splitforTextBlock(String text, boolean multiline) {
		if (multiline) {
			return regularsplitterMultiline.split(text);
		} else {
			return regularsplitter.split(text);
		}
	}
}
