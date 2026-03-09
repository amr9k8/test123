package com.adventnet.rss.impl;

import com.adventnet.rss.core.CategoryIF;
import com.adventnet.rss.core.ChannelIF;
import com.adventnet.rss.core.ItemEnclosureIF;
import com.adventnet.rss.core.ItemGuidIF;
import com.adventnet.rss.core.ItemIF;
import com.adventnet.rss.core.ItemSourceIF;
import java.io.Serializable;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Date;

public class Item implements ItemIF, Serializable {
   private long id = IdGenerator.getInstance().getId();
   private String title;
   private String description;
   private URL link;
   private Collection categories;
   private String creator;
   private String subject;
   private Date date;
   private Date found;
   private ItemGuidIF guid;
   private URL comments;
   private ItemSourceIF source;
   private ItemEnclosureIF enclosure;
   private ChannelIF channel;
   private boolean unRead;
   private String location;
   private boolean permaLink;

   public Item() {
      this(null, "[Unknown Item]", null, null);
   }

   public Item(String title, String description, URL link) {
      this(null, title, description, link);
   }

   public Item(ChannelIF channel, String title, String description, URL link) {
      this.channel = channel;
      this.title = title;
      this.description = description;
      this.link = link;
      this.categories = new ArrayList();
      this.unRead = true;
      this.unRead = true;
   }

   public long getId() {
      return this.id;
   }

   public void setId(long id) {
      this.id = id;
   }

   public ChannelIF getChannel() {
      return this.channel;
   }

   public void setChannel(ChannelIF channel) {
      this.channel = channel;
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

   public boolean getUnRead() {
      return this.unRead;
   }

   public void setUnRead(boolean val) {
      this.unRead = val;
   }

   public URL getLink() {
      return this.link;
   }

   public void setLink(URL link) {
      this.link = link;
   }

   public Collection getCategories() {
      return this.categories;
   }

   public void setCategories(Collection categories) {
      this.categories = categories;
   }

   public void addCategory(CategoryIF category) {
      this.categories.add(category);
   }

   public void removeCategory(CategoryIF category) {
      this.categories.remove(category);
   }

   public String getCreator() {
      return this.creator;
   }

   public void setCreator(String creator) {
      this.creator = creator;
   }

   public String getSubject() {
      return this.subject;
   }

   public void setSubject(String subject) {
      this.subject = subject;
   }

   public Date getDate() {
      return this.date;
   }

   public void setDate(Date date) {
      this.date = date;
   }

   public Date getFound() {
      return this.found;
   }

   public void setFound(Date found) {
      this.found = found;
   }

   public String getGuid() {
      return this.location;
   }

   public void setGuid(String location) {
      this.location = location;
   }

   public boolean isPermaLink() {
      return this.permaLink;
   }

   public void setPermaLink(boolean permaLink) {
      this.permaLink = permaLink;
   }

   public URL getComments() {
      return this.comments;
   }

   public void setComments(URL comments) {
      this.comments = comments;
   }

   public ItemSourceIF getSource() {
      return this.source;
   }

   public void setSource(ItemSourceIF source) {
      this.source = source;
   }

   public ItemEnclosureIF getEnclosure() {
      return this.enclosure;
   }

   public void setEnclosure(ItemEnclosureIF enclosure) {
      this.enclosure = enclosure;
   }

   public boolean equals(Object obj) {
      if (!(obj instanceof ItemIF)) {
         return false;
      } else {
         ItemIF cmp = (ItemIF)obj;
         boolean te;
         if (this.title != null) {
            te = this.title.equals(cmp.getTitle());
         } else {
            te = cmp.getTitle() == null;
         }

         boolean de;
         if (this.description != null) {
            de = this.description.equals(cmp.getDescription());
         } else {
            de = cmp.getDescription() == null;
         }

         boolean le;
         if (this.link != null) {
            le = this.link.toString().equals(cmp.getLink().toString());
         } else {
            le = cmp.getLink() == null;
         }

         return te && de && le;
      }
   }

   public int hashCode() {
      StringBuffer sb = new StringBuffer(64);
      sb.append(this.title).append(this.description).append(this.link);
      return sb.toString().hashCode();
   }

   public String toString() {
      return "[Item (" + this.id + "): " + this.title + "]";
   }
}
