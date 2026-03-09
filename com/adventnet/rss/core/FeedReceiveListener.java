package com.adventnet.rss.core;

public interface FeedReceiveListener {
   void processFeed(RssEvent var1);

   void errorOccured(RssEvent var1);
}
