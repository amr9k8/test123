package com.adventnet.rss.core;

import java.util.Collection;

public interface WithCategoriesMIF {
   Collection getCategories();

   void setCategories(Collection var1);

   void addCategory(CategoryIF var1);

   void removeCategory(CategoryIF var1);
}
