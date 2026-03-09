package com.adventnet.rss.impl;

import com.adventnet.rss.core.CategoryIF;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collection;

public class Category implements CategoryIF, Serializable {
   private long id = IdGenerator.getInstance().getId();
   private String title;
   private CategoryIF parent;
   private Collection children;

   public Category() {
      this("[Unnamed Category]");
   }

   public Category(String title) {
      this(null, title);
   }

   public Category(CategoryIF parent, String title) {
      this.title = title;
      this.parent = parent;
      this.children = new ArrayList();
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

   public CategoryIF getParent() {
      return this.parent;
   }

   public void setParent(CategoryIF parent) {
      this.parent = parent;
   }

   public Collection getChildren() {
      return this.children;
   }

   public void addChild(CategoryIF child) {
      this.children.add(child);
      child.setParent(this);
   }

   public void removeChild(CategoryIF child) {
      this.children.remove(child);
   }

   public boolean equals(Object obj) {
      if (!(obj instanceof CategoryIF)) {
         return false;
      } else {
         CategoryIF cmp = (CategoryIF)obj;
         return cmp.getTitle().equals(this.title) && cmp.getId() == this.id;
      }
   }

   public int hashCode() {
      return this.title.hashCode() + new Long(this.id).hashCode();
   }

   public String toString() {
      return "[Category (" + this.id + "): " + this.title + "]";
   }
}
