package com.adventnet.rss.core;

import java.net.URL;
import java.util.Date;

public interface ItemIF extends WithIdMIF, WithTitleMIF, WithCreatorMIF, WithCategoriesMIF, WithDescriptionMIF, WithLinkMIF, WithChannelMIF, WithUnreadMIF {
   String getGuid();

   void setGuid(String var1);

   boolean isPermaLink();

   void setPermaLink(boolean var1);

   URL getComments();

   void setComments(URL var1);

   ItemSourceIF getSource();

   void setSource(ItemSourceIF var1);

   ItemEnclosureIF getEnclosure();

   void setEnclosure(ItemEnclosureIF var1);

   String getSubject();

   void setSubject(String var1);

   Date getDate();

   void setDate(Date var1);

   Date getFound();

   void setFound(Date var1);
}
