package com.adventnet.rss.impl;

import com.adventnet.rss.core.ItemIF;
import com.adventnet.rss.core.ItemMetadataIF;
import java.io.Serializable;

public class ItemMetadata implements ItemMetadataIF, Serializable {
   private ItemIF item;
   private boolean markedRead;
   private int score;

   public ItemMetadata(ItemIF item) {
      this.item = item;
      this.markedRead = false;
      this.score = 100;
   }

   public ItemIF getItem() {
      return this.item;
   }

   public void setItem(ItemIF item) {
      this.item = item;
   }

   public boolean isMarkedRead() {
      return this.markedRead;
   }

   public void setMarkedRead(boolean markedRead) {
      this.markedRead = markedRead;
   }

   public int getScore() {
      return this.score;
   }

   public void setScore(int score) {
      this.score = score;
   }
}
