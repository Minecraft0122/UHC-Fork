package com.gmail.val59000mc.utils.packets;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

class OptionalPacketClassLoadingTest {

	/** Loads the real facade/bridges while hiding both optional packet libraries. */
	private static class WithoutPacketPlugins extends ClassLoader {
		WithoutPacketPlugins() {
			super(OptionalPacketClassLoadingTest.class.getClassLoader());
		}

		@Override
		protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
			synchronized (getClassLoadingLock(name)) {
				if (name.startsWith("com.comphenix.") || name.startsWith("com.github.retrooper.packetevents.")) {
					throw new ClassNotFoundException(name);
				}
				if (name.equals("com.gmail.val59000mc.utils.ProtocolUtils")
						|| name.startsWith("com.gmail.val59000mc.utils.packets.")) {
					Class<?> loaded = findLoadedClass(name);
					if (loaded == null) {
						try (var source = getParent().getResourceAsStream(name.replace('.', '/') + ".class")) {
							if (source == null) {
								throw new ClassNotFoundException(name);
								}
							byte[] bytes = source.readAllBytes();
							loaded = defineClass(name, bytes, 0, bytes.length);
						} catch (IOException e) {
							throw new ClassNotFoundException(name, e);
						}
					}
					if (resolve) {
						resolveClass(loaded);
					}
					return loaded;
				}
				return super.loadClass(name, resolve);
			}
		}
	}

	@Test
	void neitherLibraryIsRequiredToLoadFacadeOrDisablePlugin() throws Exception {
		Class<?> facade = Class.forName("com.gmail.val59000mc.utils.ProtocolUtils", true, new WithoutPacketPlugins());
		facade.getMethod("initializePacketSupport", boolean.class, boolean.class).invoke(null, false, false);
		assertEquals(false, facade.getMethod("hasNickNameSupport").invoke(null));
		facade.getMethod("shutdownPacketSupport").invoke(null);
	}

	@Test
	void automaticPacketEventsFailureLogsInfoWithoutThrowable() throws Exception {
		List<LogRecord> records = new ArrayList<>();
		Logger logger = Logger.getLogger("com.gmail.val59000mc.utils.ProtocolUtils");
		Handler capture = new Handler() {
			@Override
			public void publish(LogRecord record) {
				records.add(record);
			}

			@Override
			public void flush() {}

			@Override
			public void close() {}
		};
		logger.addHandler(capture);
		try {
			Class<?> facade = Class.forName("com.gmail.val59000mc.utils.ProtocolUtils", true, new WithoutPacketPlugins());
			facade.getMethod("initializePacketSupport", boolean.class, boolean.class).invoke(null, true, false);
			assertEquals(1, records.size());
			assertEquals(Level.INFO, records.getFirst().getLevel());
			assertNull(records.getFirst().getThrown());
			assertTrue(records.getFirst().getMessage().contains("trying ProtocolLib"));
			facade.getMethod("shutdownPacketSupport").invoke(null);
		} finally {
			logger.removeHandler(capture);
		}
	}

	@Test
	void missingApiClassesDoNotEscapeOptionalIntegration() throws Exception {
		Class<?> facade = Class.forName("com.gmail.val59000mc.utils.ProtocolUtils", true, new WithoutPacketPlugins());
		facade.getMethod("initializePacketSupport", boolean.class, boolean.class).invoke(null, true, true);
		assertEquals(false, facade.getMethod("hasNickNameSupport").invoke(null));
		facade.getMethod("shutdownPacketSupport").invoke(null);
	}
}
