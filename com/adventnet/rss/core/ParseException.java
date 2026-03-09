package com.adventnet.rss.core;

public class ParseException extends Exception {
   public ParseException() {
   }

   public ParseException(String message) {
      super(message);
   }

   public ParseException(Throwable cause) {
      super("ParseException: " + cause.getMessage());
   }
}
