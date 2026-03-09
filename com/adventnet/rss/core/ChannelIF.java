package com.adventnet.rss.core;

import java.util.Collection;
import java.util.Date;

public interface ChannelIF
   extends WithIdMIF,
   WithTitleMIF,
   WithLocationMIF,
   WithCreatorMIF,
   WithCategoriesMIF,
   WithDescriptionMIF,
   WithSiteMIF,
   ChannelObservableIF {
   String UPDATE_HOURLY = "hourly";
   String UPDATE_DAILY = "daily";
   String UPDATE_WEEKLY = "weekly";
   String UPDATE_MONTHLY = "monthly";
   String UPDATE_YEARLY = "yearly";

   String getLanguage();

   void setLanguage(String var1);

   String getPublisher();

   void setPublisher(String var1);

   String getRating();

   void setRating(String var1);

   String getGenerator();

   void setGenerator(String var1);

   String getDocs();

   void setDocs(String var1);

   int getTtl();

   void setTtl(int var1);

   ChannelFormat getFormat();

   void setFormat(ChannelFormat var1);

   Collection getItems();

   void setItems(Collection var1);

   void addItem(ItemIF var1);

   void removeItem(ItemIF var1);

   ItemIF getItem(long var1);

   ImageIF getImage();

   void setImage(ImageIF var1);

   TextInputIF getTextInput();

   void setTextInput(TextInputIF var1);

   Date getLastUpdated();

   void setLastUpdated(Date var1);

   Date getLastBuildDate();

   void setLastBuildDate(Date var1);

   Date getPubDate();

   void setPubDate(Date var1);

   CloudIF getCloud();

   void setCloud(CloudIF var1);

   String getUpdatePeriod();

   void setUpdatePeriod(String var1);

   int getUpdateFrequency();

   void setUpdateFrequency(int var1);

   Date getUpdateBase();

   void setUpdateBase(Date var1);
}
