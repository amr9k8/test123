package com.adventnet.rss.core;

import java.util.EventObject;

public class RssEvent extends EventObject {
   private ChannelIF channel = null;
   private String message = null;

   public RssEvent(ChannelIF obj, String message) {
      super(obj);
      this.channel = obj;
      this.message = message;
   }

   public ChannelIF getChannel() {
      return this.channel;
   }

   public String getMessage() {
      return this.message;
   }
}
