package com.adventnet.rss.core;

public interface ItemMetadataIF {
   int DEFAULT_SCORE = 100;

   ItemIF getItem();

   void setItem(ItemIF var1);

   boolean isMarkedRead();

   void setMarkedRead(boolean var1);

   int getScore();

   void setScore(int var1);
}
