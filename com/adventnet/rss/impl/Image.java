package com.adventnet.rss.impl;

import com.adventnet.rss.core.ImageIF;
import java.io.Serializable;
import java.net.URL;

public class Image implements ImageIF, Serializable {
   private long id = IdGenerator.getInstance().getId();
   private String title;
   private String description;
   private URL location;
   private URL link;
   private int width;
   private int height;

   public Image() {
      this("[Unknown Image]", null, null);
   }

   public Image(String title, URL location, URL link) {
      this.title = title;
      this.location = location;
      this.link = link;
   }

   public long getId() {
      return this.id;
   }

   public void setId(long id) {
      this.id = id;
   }

   public String getTitle() {
      return this.title;
   }

   public void setTitle(String title) {
      this.title = title;
   }

   public String getDescription() {
      return this.description;
   }

   public void setDescription(String description) {
      this.description = description;
   }

   public URL getLocation() {
      return this.location;
   }

   public void setLocation(URL location) {
      this.location = location;
   }

   public URL getLink() {
      return this.link;
   }

   public void setLink(URL link) {
      this.link = link;
   }

   public int getWidth() {
      return this.width;
   }

   public void setWidth(int width) {
      this.width = width;
   }

   public int getHeight() {
      return this.height;
   }

   public void setHeight(int height) {
      this.height = height;
   }
}
