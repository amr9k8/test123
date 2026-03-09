package com.adventnet.rss.poller;

import com.adventnet.rss.core.ChannelIF;
import com.adventnet.rss.core.DBConnectionListener;
import com.adventnet.rss.core.FeedReceiveListener;
import com.adventnet.rss.core.RssEvent;
import com.adventnet.rss.db.DBAdaptor;
import com.adventnet.rss.db.DBPersistence;
import com.adventnet.rss.reader.FeedLoginParams;
import com.adventnet.rss.reader.FeedObject;
import com.adventnet.rss.reader.FeedURL;
import com.adventnet.rss.reader.RetrieveFeed;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Vector;

public class FeedPoller extends Thread {
   private long interval = 20000L;
   private int timeout = 10000;
   private DBAdaptor adaptor;
   private DBPersistence persistence;
   private String productName = null;
   private boolean stop_thread = false;
   FeedReceiveListener listener;
   DBConnectionListener conListener;

   public synchronized void setPollingInterval(long interval) {
      this.interval = interval;
      this.notify();
   }

   public long getPollingInterval() {
      return this.interval;
   }

   public void setDBConnectionListener(DBConnectionListener conListener) {
      this.conListener = conListener;
   }

   public void setFeedReceiveListener(FeedReceiveListener listener) {
      this.listener = listener;
   }

   public void initialize() throws SQLException {
      Connection connection = null;

      try {
         if (this.conListener != null) {
            connection = this.conListener.getConnection();
         }

         if (connection != null) {
            this.adaptor = new DBAdaptor(connection);
            this.persistence = new DBPersistence(this.adaptor);
         }
      } catch (SQLException var3) {
         var3.printStackTrace();
         throw var3;
      }
   }

   public Vector getRetrieveFeedVector() {
      if (this.persistence != null) {
         if (this.productName != null) {
            Vector vect = (Vector)this.persistence.getFeedObjects(this.productName);
            return vect;
         } else {
            return (Vector)this.persistence.getFeedObjects();
         }
      } else {
         return null;
      }
   }

   public void setCriteria(String productName) {
      this.productName = productName;
   }

   public void setTimeout(int timeout) {
      this.timeout = timeout;
   }

   public void fetchRss(Vector feedObjectsfromDB) {
      List arrayList = null;
      ChannelIF channel = null;
      int size = -1;
      int urlsize = -1;
      RetrieveFeed feed = null;

      try {
         if (feedObjectsfromDB != null) {
            size = feedObjectsfromDB.size();

            for (int i = 0; i < size; i++) {
               FeedObject obj = (FeedObject)feedObjectsfromDB.elementAt(i);
               feed = new RetrieveFeed(obj);
               feed.setTimeout(this.timeout);
               feed.initializeConnections();
               FeedLoginParams loginDetails = obj.getFeedLoginParams();
               if (loginDetails != null) {
                  Vector feedVect = (Vector)loginDetails.getFeedURLObjects();
                  if (feedVect != null) {
                     urlsize = feedVect.size();

                     for (int j = 0; j < size; j++) {
                        channel = feed.getDataAndParse((FeedURL)feedVect.get(j));
                        if (channel != null && this.listener != null) {
                           this.listener.processFeed(new RssEvent(channel, "Successfully Received"));
                        }
                     }
                  }
               }
            }
         } else {
            System.out
               .println(
                  "RSS_FRAMEWORK : The FeedObjects Vector is Null. Please ensure whether the dbConnectionListener are properly implemented and the feed related tables are populated with the rows. \n"
               );
         }
      } catch (Exception var16) {
         var16.printStackTrace();
         if (this.listener != null) {
            this.listener.errorOccured(new RssEvent(null, var16.getMessage()));
         }
      } finally {
         if (feed != null) {
            feed.releaseConnection();
         }
      }
   }

   public void fetchRss() {
      Vector vect = this.getRetrieveFeedVector();
      this.fetchRss(vect);
   }

   synchronized void waituntilrelease() {
      try {
         this.wait(this.interval);
      } catch (Exception var2) {
         var2.printStackTrace();
      }
   }

   public void run() {
      try {
         System.out.println("RSS Retrieve Feed Poller is Started \n");
         this.initialize();

         while (!this.stop_thread) {
            this.fetchRss();
            this.waituntilrelease();
         }

         System.out.println("RSS Retrieve Feed Poller is Stopped \n");
      } catch (Exception var2) {
         var2.printStackTrace();
      }
   }

   public synchronized boolean STOP_THREAD() {
      if (this.stop_thread) {
         return true;
      } else {
         this.stop_thread = true;
         this.notify();
         return true;
      }
   }
}
