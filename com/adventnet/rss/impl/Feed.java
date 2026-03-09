package com.adventnet.rss.impl;

import com.adventnet.rss.core.ChannelIF;
import com.adventnet.rss.core.FeedIF;
import java.io.Serializable;
import java.net.URL;
import java.util.Date;

public class Feed implements FeedIF, Serializable {
   private String title;
   private String text;
   private URL location;
   private URL site;
   private String contentType;
   private String copyright;
   private Date dateFound;
   private Date lastUpdated;
   private ChannelIF feed;

   public Feed() {
      this("No title");
   }

   public Feed(ChannelIF channel) {
      this.setChannel(channel);
      this.setTitle(channel.getTitle());
      this.setLocation(channel.getLocation());
      this.setSite(channel.getSite());
      this.setCopyright(channel.getCopyright());
   }

   public Feed(String title) {
      this.title = title;
   }

   public String getContentType() {
      return this.contentType;
   }

   public String getCopyright() {
      return this.copyright;
   }

   public Date getDateFound() {
      return this.dateFound;
   }

   public Date getLastUpdated() {
      return this.lastUpdated;
   }

   public URL getLocation() {
      return this.location;
   }

   public URL getSite() {
      return this.site;
   }

   public String getText() {
      return this.text;
   }

   public String getTitle() {
      return this.title;
   }

   public void setContentType(String string) {
      this.contentType = string;
   }

   public void setCopyright(String string) {
      this.copyright = string;
   }

   public void setDateFound(Date date) {
      this.dateFound = date;
   }

   public void setLastUpdated(Date date) {
      this.lastUpdated = date;
   }

   public void setLocation(URL location) {
      this.location = location;
   }

   public void setSite(URL site) {
      this.site = site;
   }

   public void setText(String string) {
      this.text = string;
   }

   public void setTitle(String string) {
      this.title = string;
   }

   public ChannelIF getChannel() {
      return this.feed;
   }

   public void setChannel(ChannelIF channelIF) {
      this.feed = channelIF;
   }
}
