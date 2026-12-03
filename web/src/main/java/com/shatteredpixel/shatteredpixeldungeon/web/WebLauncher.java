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

import com.badlogic.gdx.Files;
import com.github.xpenatan.gdx.teavm.backends.web.WebApplication;
import com.github.xpenatan.gdx.teavm.backends.web.WebApplicationConfiguration;
import com.shatteredpixel.shatteredpixeldungeon.ShatteredPixelDungeon;
import com.watabou.noosa.Game;
import com.watabou.utils.FileUtils;
import com.watabou.utils.Reflection;

//Browser entry point. Compiled to JavaScript by gdx-teavm.
public class WebLauncher {

	public static void main(String[] args) {
		Game.version = WebVersion.NAME;
		Game.versionCode = WebVersion.CODE;

		//class lookups (save files, item/buff creation) use a generated table instead of reflection
		Reflection.provider = new WebReflection();

		//saves, settings and rankings live in the browser's IndexedDB-backed local storage
		FileUtils.setDefaultFileProperties(Files.FileType.Local, "");

		WebApplicationConfiguration config = new WebApplicationConfiguration("canvas");
		//0 x 0 means the canvas follows the browser window size
		config.width = 0;
		config.height = 0;
		//render at the device's real pixel density so pixel art stays crisp on phones
		config.usePhysicalPixels = true;
		config.antialiasing = false;
		config.useGL30 = false;
		config.showDownloadLogs = false;
		config.storagePrefix = "shpd";
		config.preloadListener = assetLoader -> assetLoader.loadScript("freetype.js");

		new WebApplication(new ShatteredPixelDungeon(new WebPlatformSupport()), config);
	}
}
