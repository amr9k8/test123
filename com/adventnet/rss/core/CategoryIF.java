package com.adventnet.rss.core;

public interface CategoryIF extends WithIdMIF, WithTitleMIF, WithChildrenMIF {
   CategoryIF getParent();

   void setParent(CategoryIF var1);

   void addChild(CategoryIF var1);

   void removeChild(CategoryIF var1);
}
