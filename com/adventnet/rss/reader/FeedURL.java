package com.adventnet.rss.reader;

import com.adventnet.rss.impl.IdGenerator;

public class FeedURL {
   private long id = IdGenerator.getInstance().getId();
   private long feedLoginId;
   private String feedUrl;
   private String feedName;

   public FeedURL() {
   }

   public FeedURL(String feedName, String feedUrl) {
      this.feedName = feedName;
      this.feedUrl = feedUrl;
   }

   public long getFeedID() {
      return this.id;
   }

   public void setFeedID(long id) {
      this.id = id;
   }

   public long getFeedLoginID() {
      return this.feedLoginId;
   }

   public void setFeedLoginID(long feedLoginId) {
      this.feedLoginId = feedLoginId;
   }

   public String getFeedUrl() {
      return this.feedUrl;
   }

   public void setFeedUrl(String feedUrl) {
      this.feedUrl = feedUrl;
   }

   public String getFeedName() {
      return this.feedName;
   }

   public void setFeedName(String feedName) {
      this.feedName = feedName;
   }
}
