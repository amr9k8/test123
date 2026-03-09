package com.adventnet.rss.core;

public class UnsupportedFormatException extends ParseException {
   public UnsupportedFormatException() {
   }

   public UnsupportedFormatException(String message) {
      super(message);
   }

   public UnsupportedFormatException(Throwable cause) {
      super("UnsupportedFormatException: " + cause.getMessage());
   }
}
