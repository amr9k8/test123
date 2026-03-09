package com.adventnet.rss.impl;

import com.adventnet.rss.core.CategoryIF;
import com.adventnet.rss.core.ChannelFormat;
import com.adventnet.rss.core.ChannelIF;
import com.adventnet.rss.core.ChannelObserverIF;
import com.adventnet.rss.core.CloudIF;
import com.adventnet.rss.core.ImageIF;
import com.adventnet.rss.core.ItemIF;
import com.adventnet.rss.core.TextInputIF;
import java.io.Serializable;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Vector;

public class Channel implements ChannelIF, Serializable {
   private long id;
   private String title;
   private String description;
   private URL location;
   private URL site;
   private String creator;
   private String publisher;
   private String language;
   private ChannelFormat format;
   private Collection items;
   private ImageIF image;
   private CloudIF cloud;
   private TextInputIF textInput;
   private String copyright;
   private Collection categories;
   private Date lastUpdated;
   private Date lastBuild;
   private Date pubDate;
   private String rating;
   private String generator;
   private String docs;
   private int ttl = -1;
   private String updatePeriod = null;
   private int updateFrequency = -1;
   private Date updateBase;
   private static int hasLinkedMap = -1;
   private static int hasLinkedHashMap = -1;
   private transient Collection observers;

   public Channel() {
      this((String)null);
   }

   public Channel(String title) {
      this.id = IdGenerator.getInstance().getId();
      this.title = title;
      this.items = new Vector();
      this.categories = new ArrayList();
      this.observers = new ArrayList();
      this.format = ChannelFormat.UNKNOWN_CHANNEL_FORMAT;
      this.lastUpdated = new Date();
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

   public URL getSite() {
      return this.site;
   }

   public void setSite(URL site) {
      this.site = site;
   }

   public String getCreator() {
      return this.creator;
   }

   public void setCreator(String creator) {
      this.creator = creator;
   }

   public String getPublisher() {
      return this.publisher;
   }

   public void setPublisher(String publisher) {
      this.publisher = publisher;
   }

   public String getLanguage() {
      return this.language;
   }

   public void setLanguage(String language) {
      this.language = language;
   }

   public String getRating() {
      return this.rating;
   }

   public void setRating(String rating) {
      this.rating = rating;
   }

   public CloudIF getCloud() {
      return this.cloud;
   }

   public void setCloud(CloudIF cloud) {
      this.cloud = cloud;
   }

   public String getGenerator() {
      return this.generator;
   }

   public void setGenerator(String generator) {
      this.generator = generator;
   }

   public String getDocs() {
      return this.docs;
   }

   public void setDocs(String docs) {
      this.docs = docs;
   }

   public int getTtl() {
      return this.ttl;
   }

   public void setTtl(int ttl) {
      this.ttl = ttl;
   }

   public ChannelFormat getFormat() {
      return this.format;
   }

   public void setFormat(ChannelFormat format) {
      this.format = format;
   }

   public Collection getItems() {
      return this.items;
   }

   public void setItems(Collection col) {
      this.items = col;
   }

   public void addItem(ItemIF item) {
      this.items.add(item);
      item.setChannel(this);
      this.notifyObserversItemAdded(item);
   }

   public void removeItem(ItemIF item) {
      this.items.remove(new Long(item.getId()));
   }

   public ItemIF getItem(long anId) {
      return null;
   }

   public ImageIF getImage() {
      return this.image;
   }

   public void setImage(ImageIF image) {
      this.image = image;
   }

   public TextInputIF getTextInput() {
      return this.textInput;
   }

   public void setTextInput(TextInputIF textInput) {
      this.textInput = textInput;
   }

   public String getCopyright() {
      return this.copyright;
   }

   public void setCopyright(String copyright) {
      this.copyright = copyright;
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

   public Date getLastUpdated() {
      return this.lastUpdated;
   }

   public void setLastUpdated(Date lastUpdated) {
      this.lastUpdated = lastUpdated;
      this.notifyObserversChannelUpdated();
   }

   public Date getLastBuildDate() {
      return this.lastBuild;
   }

   public void setLastBuildDate(Date date) {
      this.lastBuild = date;
   }

   public Date getPubDate() {
      return this.pubDate;
   }

   public void setPubDate(Date pubDate) {
      this.pubDate = pubDate;
   }

   public void setAllProperties(ChannelIF sourceChan) {
      this.setTitle(sourceChan.getTitle());
      this.setDescription(sourceChan.getDescription());
      this.setSite(sourceChan.getSite());
      this.setCreator(sourceChan.getCreator());
      this.setCopyright(sourceChan.getCopyright());
      this.setPublisher(sourceChan.getPublisher());
      this.setLanguage(sourceChan.getLanguage());
      this.setImage(sourceChan.getImage());
      this.setTextInput(sourceChan.getTextInput());
      this.setRating(sourceChan.getRating());
      this.setGenerator(sourceChan.getGenerator());
      this.setDocs(sourceChan.getDocs());
      this.setTtl(sourceChan.getTtl());
      this.setCloud(sourceChan.getCloud());
      this.setLastBuildDate(sourceChan.getLastBuildDate());
      this.setUpdateBase(sourceChan.getUpdateBase());
      this.setUpdateFrequency(sourceChan.getUpdateFrequency());
      this.setUpdatePeriod(sourceChan.getUpdatePeriod());
      this.setPubDate(sourceChan.getPubDate());
   }

   public String getUpdatePeriod() {
      return this.updatePeriod;
   }

   public void setUpdatePeriod(String updatePeriod) {
      this.updatePeriod = updatePeriod;
   }

   public int getUpdateFrequency() {
      return this.updateFrequency;
   }

   public void setUpdateFrequency(int updateFrequency) {
      this.updateFrequency = updateFrequency;
   }

   public Date getUpdateBase() {
      return this.updateBase;
   }

   public void setUpdateBase(Date updateBase) {
      this.updateBase = updateBase;
   }

   public void addObserver(ChannelObserverIF o) {
      this.observers.add(o);
   }

   public void removeObserver(ChannelObserverIF o) {
      this.observers.remove(o);
   }

   public boolean equals(Object obj) {
      if (!(obj instanceof ChannelIF)) {
         return false;
      } else {
         ChannelIF cmp = (ChannelIF)obj;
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
         if (this.location != null) {
            le = this.location.toString().equals(cmp.getLocation().toString());
         } else {
            le = cmp.getLocation() == null;
         }

         return te && de && le;
      }
   }

   public int hashCode() {
      StringBuffer sb = new StringBuffer(64);
      sb.append(this.title).append(this.description).append(this.location);
      return sb.toString().hashCode();
   }

   public String toString() {
      return "[Basic Channel (" + this.id + "): " + this.title + " (" + this.location + " )]";
   }

   private void notifyObserversItemAdded(ItemIF newItem) {
      for (ChannelObserverIF o : this.observers) {
         o.itemAdded(newItem);
      }
   }

   private void notifyObserversChannelUpdated() {
      for (ChannelObserverIF o : this.observers) {
         o.channelRetrieved(this);
      }
   }

   private static Map getMap() {
      return (Map)(checkLinkedHashMap() ? Channel.JDK14MapFactory.getLinkedHashMap() : new HashMap());
   }

   private static boolean checkLinkedMap3() {
      if (hasLinkedMap == -1) {
         try {
            Class.forName("org.apache.commons.collections.map.LinkedMap");
            hasLinkedMap = 1;
         } catch (ClassNotFoundException var1) {
            hasLinkedMap = 0;
         }
      }

      return hasLinkedMap == 1;
   }

   private static boolean checkLinkedHashMap() {
      if (hasLinkedHashMap == -1) {
         try {
            Class.forName("java.util.LinkedHashMap");
            hasLinkedHashMap = 1;
         } catch (ClassNotFoundException var1) {
            hasLinkedHashMap = 0;
         }
      }

      return hasLinkedHashMap == 1;
   }

   private static final class CommonsCollections3MapFactory {
   }

   private static final class JDK14MapFactory {
      static Map getLinkedHashMap() {
         return new LinkedHashMap();
      }
   }
}
