package com.adventnet.rss.impl;

import com.adventnet.rss.core.TextInputIF;
import java.io.Serializable;
import java.net.URL;

public class TextInput implements TextInputIF, Serializable {
   private long id = IdGenerator.getInstance().getId();
   private String title;
   private String description;
   private String name;
   private URL link;

   public TextInput() {
      this("[Unknown TextInput]", null, null, null);
   }

   public TextInput(String title, String description, String name, URL link) {
      this.title = title;
      this.description = description;
      this.name = name;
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

   public String getName() {
      return this.name;
   }

   public void setName(String name) {
      this.name = name;
   }

   public URL getLink() {
      return this.link;
   }

   public void setLink(URL link) {
      this.link = link;
   }
}
