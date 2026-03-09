package com.adventnet.rss.core;

public class ChannelBuilderException extends Exception {
   public ChannelBuilderException() {
   }

   public ChannelBuilderException(String message) {
      super(message);
   }

   public ChannelBuilderException(Throwable cause) {
      super("ChannelBuilderException: " + cause.getMessage());
   }
}
