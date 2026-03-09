package com.adventnet.rss.core;

import java.util.Collection;

public interface ChannelGroupIF extends WithIdMIF, WithTitleMIF, WithChildrenMIF {
   void add(ChannelIF var1);

   void remove(ChannelIF var1);

   Collection getAll();

   ChannelIF getById(long var1);

   ChannelGroupIF getParent();

   void setParent(ChannelGroupIF var1);

   void addChild(ChannelGroupIF var1);

   void removeChild(ChannelGroupIF var1);
}
