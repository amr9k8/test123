package com.adventnet.rss.impl;

import com.adventnet.rss.core.ItemGuidIF;
import com.adventnet.rss.core.ItemIF;
import java.io.Serializable;

public class ItemGuid implements ItemGuidIF, Serializable {
   private ItemIF item;
   private String location;
   private boolean permaLink;

   public ItemGuid(ItemIF item) {
      this(item, null, true);
   }

   public ItemGuid(ItemIF item, String location, boolean permaLink) {
      this.item = item;
      this.location = location;
      this.permaLink = permaLink;
   }

   public ItemIF getItem() {
      return this.item;
   }

   public void setItem(ItemIF item) {
      this.item = item;
   }

   public String getLocation() {
      return this.location;
   }

   public void setLocation(String location) {
      this.location = location;
   }

   public boolean isPermaLink() {
      return this.permaLink;
   }

   public void setPermaLink(boolean permaLink) {
      this.permaLink = permaLink;
   }
}
