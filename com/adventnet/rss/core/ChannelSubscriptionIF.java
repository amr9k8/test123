package com.adventnet.rss.core;

public interface ChannelSubscriptionIF extends WithChannelMIF {
   boolean isActive();

   void setActive(boolean var1);

   int getUpdateInterval();

   void setUpdateInterval(int var1);
}
