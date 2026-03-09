package com.adventnet.rss.reader;

public class FeedObject {
   FeedLoginParams loginParams;
   FeedProxyParams proxyParams;
   FeedURL url;

   public void setFeedLoginParams(FeedLoginParams loginParams) {
      this.loginParams = loginParams;
   }

   public void setFeedProxyParams(FeedProxyParams proxyParams) {
      this.proxyParams = proxyParams;
   }

   public FeedLoginParams getFeedLoginParams() {
      return this.loginParams;
   }

   public FeedProxyParams getFeedProxyParams() {
      return this.proxyParams;
   }

   public void setFeedURL(FeedURL url) {
      this.url = url;
   }

   public FeedURL getFeedURL() {
      return this.url;
   }
}
