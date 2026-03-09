package com.adventnet.rss.impl;

import com.adventnet.rss.core.ChannelIF;
import com.adventnet.rss.core.ChannelSubscriptionIF;
import java.io.Serializable;

public class ChannelSubscription implements ChannelSubscriptionIF, Serializable {
   private ChannelIF channel;
   private boolean active;
   private int updateInterval;

   public ChannelSubscription(ChannelIF channel) {
      this(channel, false, 10800);
   }

   public ChannelSubscription(ChannelIF channel, boolean active, int interval) {
      this.channel = channel;
      this.active = active;
      this.updateInterval = interval;
   }

   public ChannelIF getChannel() {
      return this.channel;
   }

   public void setChannel(ChannelIF channel) {
      this.channel = channel;
   }

   public boolean isActive() {
      return this.active;
   }

   public void setActive(boolean active) {
      this.active = active;
   }

   public int getUpdateInterval() {
      return this.updateInterval;
   }

   public void setUpdateInterval(int interval) {
      this.updateInterval = interval;
   }
}
