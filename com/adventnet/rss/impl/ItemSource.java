package com.adventnet.rss.impl;

import com.adventnet.rss.core.ItemIF;
import com.adventnet.rss.core.ItemSourceIF;
import java.io.Serializable;
import java.util.Date;

public class ItemSource implements ItemSourceIF, Serializable {
   private ItemIF item;
   private String name;
   private String location;
   private Date timestamp;

   public ItemSource(ItemIF item) {
      this(item, null, null, null);
   }

   public ItemSource(ItemIF item, String name, String location, Date timestamp) {
      this.item = item;
      this.name = name;
      this.location = location;
      this.timestamp = timestamp;
   }

   public ItemIF getItem() {
      return this.item;
   }

   public void setItem(ItemIF item) {
      this.item = item;
   }

   public String getName() {
      return this.name;
   }

   public void setName(String name) {
      this.name = name;
   }

   public String getLocation() {
      return this.location;
   }

   public void setLocation(String location) {
      this.location = location;
   }

   public Date getTimestamp() {
      return this.timestamp;
   }

   public void setTimestamp(Date timestamp) {
      this.timestamp = timestamp;
   }
}
