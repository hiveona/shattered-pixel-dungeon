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

package com.watabou.utils;

import com.badlogic.gdx.utils.reflect.ClassReflection;
import com.watabou.noosa.Game;

//wrapper for libGDX reflection
public class Reflection {

	//Optional replacement for reflection. Platforms without full reflection (the web build)
	// set this to a generated lookup table of the game's classes.
	public interface Provider {
		//returns null if the class is unknown
		Class forName( String name );
		//returns null if the class is unknown or can't be instantiated
		<T> T newInstance( Class<T> cls );
	}

	public static Provider provider = null;
	
	public static boolean isMemberClass( Class cls ){
		if (provider != null) return false; //only used for sanity checks, which the provider can't do
		return ClassReflection.isMemberClass(cls);
	}
	
	public static boolean isStatic( Class cls ){
		if (provider != null) return true;
		return ClassReflection.isStaticClass(cls);
	}
	
	public static <T> T newInstance( Class<T> cls ){
		try {
			return newInstanceUnhandled(cls);
		} catch (Exception e) {
			Game.reportException(e);
			return null;
		}
	}
	
	public static <T> T newInstanceUnhandled( Class<T> cls ) throws Exception {
		if (provider != null){
			T result = provider.newInstance(cls);
			if (result != null) return result;
			throw new Exception("Cannot instantiate class: " + (cls == null ? "null" : cls.getName()));
		}
		return ClassReflection.newInstance(cls);
	}
	
	public static Class forName( String name ){
		try {
			return forNameUnhandled( name );
		} catch (Exception e) {
			Game.reportException(e);
			return null;
		}
	}
	
	public static Class forNameUnhandled( String name ) throws Exception {
		if (provider != null){
			Class result = provider.forName(name);
			if (result != null) return result;
			throw new ClassNotFoundException(name);
		}
		return ClassReflection.forName( name );
	}
	
}
