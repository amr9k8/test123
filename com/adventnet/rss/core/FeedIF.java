package com.adventnet.rss.core;

import java.util.Date;

public interface FeedIF extends WithTitleMIF, WithLocationMIF, WithChannelMIF, WithSiteMIF {
   String getText();

   void setText(String var1);

   String getContentType();

   void setContentType(String var1);

   Date getDateFound();

   void setDateFound(Date var1);

   Date getLastUpdated();

   void setLastUpdated(Date var1);
}
