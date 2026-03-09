package com.adventnet.mfw.message;

public class ListenerToFilter {
   public MessageListener listener = null;
   public MessageFilter filter = null;

   public ListenerToFilter(MessageListener lis, MessageFilter fil) {
      this.listener = lis;
      this.filter = fil;
   }

   public MessageListener getListener() {
      return this.listener;
   }

   public MessageFilter getFilter() {
      return this.filter;
   }
}
