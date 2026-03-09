package com.adventnet.rss.core;

import java.util.Collection;

public interface UserIF extends WithIdMIF, WithNameMIF {
   Collection getChannelSubscriptions();

   void addChannelSubscription(ChannelSubscriptionIF var1);

   void removeChannelSubscription(ChannelSubscriptionIF var1);

   Collection getItemMetadata();

   void addItemMetadata(ItemMetadataIF var1);

   void removeItemMetadata(ItemMetadataIF var1);
}
