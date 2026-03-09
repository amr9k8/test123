package com.adventnet.mfw.logging;

import java.util.logging.LogManager;

public class MickeySimpleFormatter extends DefaultFormatter {
   private static final String PATTERN = "%T| %M";

   public MickeySimpleFormatter() {
      String pattern = LogManager.getLogManager().getProperty("com.adventnet.mfw.logging.MickeySimpleFormatter.pattern");
      this.setPattern(pattern != null ? pattern : "%T| %M");
   }
}
