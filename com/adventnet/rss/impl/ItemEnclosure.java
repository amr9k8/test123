package com.adventnet.rss.impl;

import com.adventnet.rss.core.ItemEnclosureIF;
import com.adventnet.rss.core.ItemIF;
import java.io.Serializable;
import java.net.URL;

public class ItemEnclosure implements ItemEnclosureIF, Serializable {
   private ItemIF item;
   private URL location;
   private int length;
   private String type;

   public ItemEnclosure(ItemIF item) {
      this(item, null, null, -1);
   }

   public ItemEnclosure(ItemIF item, URL location, String type, int length) {
      this.item = item;
      this.location = location;
      this.type = type;
      this.length = length;
   }

   public ItemIF getItem() {
      return this.item;
   }

   public void setItem(ItemIF item) {
      this.item = item;
   }

   public URL getLocation() {
      return this.location;
   }

   public void setLocation(URL location) {
      this.location = location;
   }

   public String getType() {
      return this.type;
   }

   public void setType(String type) {
      this.type = type;
   }

   public int getLength() {
      return this.length;
   }

   public void setLength(int length) {
      this.length = length;
   }
}
