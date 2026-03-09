package com.adventnet.rss.core;

public interface ImageIF extends WithIdMIF, WithTitleMIF, WithLocationMIF, WithDescriptionMIF, WithLinkMIF {
   int getWidth();

   void setWidth(int var1);

   int getHeight();

   void setHeight(int var1);
}
