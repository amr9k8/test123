package com.adventnet.rss.parser;

import com.adventnet.rss.core.ChannelBuilderIF;
import com.adventnet.rss.core.ChannelFormat;
import com.adventnet.rss.core.ChannelIF;
import com.adventnet.rss.core.ImageIF;
import com.adventnet.rss.core.ItemIF;
import com.adventnet.rss.core.ItemSourceIF;
import com.adventnet.rss.core.ParseException;
import com.adventnet.rss.core.TextInputIF;
import com.adventnet.rss.utils.ParserUtils;
import java.net.URL;
import java.util.Date;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.jdom.Attribute;
import org.jdom.Element;
import org.jdom.Namespace;

class RSS_1_0_Parser {
   private static Log logger = LogFactory.getLog(
      RSS_1_0_Parser.class$com$adventnet$rss$parser$RSS_1_0_Parser == null
         ? (RSS_1_0_Parser.class$com$adventnet$rss$parser$RSS_1_0_Parser = class$("com.adventnet.rss.parser.RSS_1_0_Parser"))
         : RSS_1_0_Parser.class$com$adventnet$rss$parser$RSS_1_0_Parser
   );
   // $VF: synthetic field
   static Class class$com$adventnet$rss$parser$RSS_1_0_Parser;

   static ChannelIF parse(ChannelBuilderIF cBuilder, Element root) throws ParseException {
      if (cBuilder == null) {
         throw new RuntimeException("Without builder no channel can be created.");
      } else {
         Date dateParsed = new Date();
         Namespace defNS = ParserUtils.getDefaultNS(root);
         if (defNS == null) {
            defNS = Namespace.NO_NAMESPACE;
            logger.info("No default namespace found.");
         }

         Namespace dcNS = ParserUtils.getNamespace(root, "dc");
         if (dcNS == null) {
            dcNS = defNS;
         }

         Namespace syNS = ParserUtils.getNamespace(root, "sy");
         Namespace agNS = ParserUtils.getNamespace(root, "ag");
         Namespace adminNS = ParserUtils.getNamespace(root, "admin");
         Namespace dctermsNS = ParserUtils.getNamespace(root, "dcterms");
         Namespace annotateNS = ParserUtils.getNamespace(root, "annotate");
         Namespace rss091NS = ParserUtils.getNamespace(root, "rss091");
         Element channel = root.getChild("channel", defNS);
         if (channel == null) {
            logger.warn("Channel element could not be retrieved from feed.");
            throw new ParseException("No channel element found in feed.");
         } else {
            ChannelIF chnl = cBuilder.createChannel(channel.getChildTextTrim("title", defNS));
            chnl.setFormat(ChannelFormat.RSS_1_0);
            chnl.setDescription(channel.getChildTextTrim("description", defNS));
            chnl.setSite(ParserUtils.getURL(channel.getChildTextTrim("link", defNS)));
            Element creator = channel.getChild("creator", dcNS);
            if (creator == null) {
               creator = channel.getChild("managingEditor", rss091NS);
            }

            if (creator != null) {
               chnl.setCreator(creator.getTextTrim());
            }

            String publisher = channel.getChildTextTrim("publisher", dcNS);
            if (publisher == null) {
               Element elErrorReportsTo = channel.getChild("errorReportsTo", adminNS);
               if (elErrorReportsTo != null) {
                  publisher = elErrorReportsTo.getAttributeValue("resource", ParserUtils.getNamespace(elErrorReportsTo, "rdf"));
               }
            }

            if (publisher == null) {
               publisher = channel.getChildTextTrim("webMaster", rss091NS);
            }

            chnl.setPublisher(publisher);
            Element language = channel.getChild("language", dcNS);
            if (language == null) {
               language = channel.getChild("language", rss091NS);
            }

            if (language != null) {
               chnl.setLanguage(language.getTextTrim());
            }

            Element copyright = channel.getChild("rights", dcNS);
            if (copyright == null) {
               copyright = channel.getChild("copyright", rss091NS);
            }

            if (copyright != null) {
               chnl.setCopyright(copyright.getTextTrim());
            }

            Element rating = channel.getChild("rating", rss091NS);
            if (rating != null) {
               chnl.setRating(rating.getTextTrim());
            }

            chnl.setDocs(defNS.getURI());
            Element pubDate = channel.getChild("date", dcNS);
            if (pubDate == null) {
               pubDate = channel.getChild("issued", dctermsNS);
            }

            if (pubDate == null) {
               pubDate = channel.getChild("pubdate", rss091NS);
            }

            if (pubDate != null) {
               chnl.setPubDate(ParserUtils.getDate(pubDate.getTextTrim()));
            }

            Element lastBuildDate = channel.getChild("lastBuildDate");
            if (lastBuildDate == null) {
               lastBuildDate = channel.getChild("modified", dctermsNS);
            }

            if (lastBuildDate == null) {
               lastBuildDate = channel.getChild("lastBuildDate", rss091NS);
            }

            if (lastBuildDate != null) {
               chnl.setLastBuildDate(ParserUtils.getDate(lastBuildDate.getTextTrim()));
            }

            Element elGenerator = channel.getChild("generatorAgent", adminNS);
            if (elGenerator != null) {
               Attribute generator = elGenerator.getAttribute("resource", ParserUtils.getNamespace(elGenerator, "rdf"));
               if (generator != null) {
                  chnl.setGenerator(generator.getValue());
               }
            }

            Element updatePeriod = channel.getChild("updatePeriod", syNS);
            if (updatePeriod != null) {
               chnl.setUpdatePeriod(updatePeriod.getTextTrim());
            }

            Element updateFrequency = channel.getChild("updateFrequency", syNS);
            if (updateFrequency != null) {
               chnl.setUpdateFrequency(new Integer(updateFrequency.getTextTrim()));
            }

            Element updateBase = channel.getChild("updateBase", syNS);
            if (updateBase != null) {
               chnl.setUpdateBase(ParserUtils.getDate(updateBase.getTextTrim()));
            }

            if (updatePeriod != null && updateFrequency != null) {
               int ttl = getTtl(chnl.getUpdatePeriod(), chnl.getUpdateFrequency());
               chnl.setTtl(ttl);
            }

            for (Element item : root.getChildren("item", defNS)) {
               Element elTitle = item.getChild("title", defNS);
               String strTitle = "<No Title>";
               if (elTitle != null) {
                  strTitle = elTitle.getTextTrim();
               }

               if (logger.isDebugEnabled()) {
                  logger.debug("Item element found (" + strTitle + ").");
               }

               Element elLink = item.getChild("link", defNS);
               String strLink = "";
               if (elLink != null) {
                  strLink = elLink.getTextTrim();
               }

               Element elDesc = item.getChild("description", defNS);
               if (elDesc == null) {
                  elDesc = item.getChild("description", dcNS);
               }

               String strDesc = "";
               if (elDesc != null) {
                  strDesc = elDesc.getTextTrim();
               }

               ItemIF rssItem = cBuilder.createItem(chnl, strTitle, strDesc, ParserUtils.getURL(strLink));
               rssItem.setFound(dateParsed);
               Element elCreator = item.getChild("creator", dcNS);
               if (elCreator != null) {
                  rssItem.setCreator(elCreator.getTextTrim());
               }

               Element elSubject = item.getChild("subject", dcNS);
               if (elSubject != null) {
                  rssItem.setSubject(elSubject.getTextTrim());
               }

               Element elDate = item.getChild("date", dcNS);
               if (elDate != null) {
                  rssItem.setDate(ParserUtils.getDate(elDate.getTextTrim()));
               }

               String sourceName = null;
               String sourceLocation = null;
               Date sourceTimestamp = null;
               Element elSourceURL = item.getChild("sourceURL", agNS);
               if (elSourceURL == null) {
                  elSourceURL = item.getChild("source", dcNS);
                  if (elSourceURL != null) {
                     sourceLocation = elSourceURL.getTextTrim();
                     sourceName = "Source";
                  }
               } else {
                  sourceLocation = elSourceURL.getTextTrim();
                  Element elSourceName = item.getChild("source", agNS);
                  if (elSourceName != null) {
                     sourceName = elSourceName.getTextTrim();
                  }

                  Element elSourceTimestamp = item.getChild("timestamp", agNS);
                  if (elSourceTimestamp != null) {
                     sourceTimestamp = ParserUtils.getDate(elSourceTimestamp.getTextTrim());
                  }
               }

               if (sourceLocation != null) {
                  ItemSourceIF itemSource = cBuilder.createItemSource(rssItem, sourceName, sourceLocation, sourceTimestamp);
                  rssItem.setSource(itemSource);
               }

               Element elReference = item.getChild("reference", annotateNS);
               if (elReference != null) {
                  Attribute resource = elReference.getAttribute("resource", ParserUtils.getNamespace(elReference, "rdf"));
                  if (resource != null) {
                     URL resourceURL = ParserUtils.getURL(resource.getValue());
                     if (resourceURL != null) {
                        rssItem.setComments(resourceURL);
                     }
                  }
               }
            }

            Element image = root.getChild("image", defNS);
            if (image != null) {
               ImageIF rssImage = cBuilder.createImage(
                  image.getChildTextTrim("title", defNS),
                  ParserUtils.getURL(image.getChildTextTrim("url", defNS)),
                  ParserUtils.getURL(image.getChildTextTrim("link", defNS))
               );
               Element imgWidth = image.getChild("width", defNS);
               if (imgWidth != null) {
                  try {
                     rssImage.setWidth(Integer.parseInt(imgWidth.getTextTrim()));
                  } catch (NumberFormatException var45) {
                     logger.warn(var45);
                  }
               }

               Element imgHeight = image.getChild("height", defNS);
               if (imgHeight != null) {
                  try {
                     rssImage.setHeight(Integer.parseInt(imgHeight.getTextTrim()));
                  } catch (NumberFormatException var44) {
                     logger.warn(var44);
                  }
               }

               Element imgDescr = image.getChild("description", defNS);
               if (imgDescr != null) {
                  rssImage.setDescription(imgDescr.getTextTrim());
               }

               chnl.setImage(rssImage);
            }

            Element txtinp = root.getChild("textinput", defNS);
            if (txtinp != null) {
               String tiTitle = null;
               if (txtinp.getChild("title", defNS) != null) {
                  tiTitle = txtinp.getChild("title", defNS).getTextTrim();
               }

               String tiDescr = null;
               if (txtinp.getChild("description", defNS) != null) {
                  tiDescr = txtinp.getChild("description", defNS).getTextTrim();
               }

               String tiName = null;
               if (txtinp.getChild("name", defNS) != null) {
                  tiName = txtinp.getChild("name", defNS).getTextTrim();
               }

               URL tiLink = null;
               if (txtinp.getChild("link", defNS) != null) {
                  tiLink = ParserUtils.getURL(txtinp.getChild("link", defNS).getTextTrim());
               }

               TextInputIF rssTextInput = cBuilder.createTextInput(tiTitle, tiDescr, tiName, tiLink);
               chnl.setTextInput(rssTextInput);
            }

            chnl.setLastUpdated(dateParsed);
            return chnl;
         }
      }
   }

   private static int getTtl(String updatePeriod, int updateFrequency) {
      int minutes = -1;
      if (updatePeriod.equals("hourly")) {
         minutes = 60;
      } else if (updatePeriod.equals("daily")) {
         minutes = 1440;
      } else if (updatePeriod.equals("weekly")) {
         minutes = 10080;
      } else if (updatePeriod.equals("monthly")) {
         minutes = 43200;
      } else if (updatePeriod.equals("yearly")) {
         minutes = 525600;
      } else {
         minutes = 1440;
      }

      return minutes / updateFrequency;
   }

   // $VF: synthetic method
   static Class class$(String x0) {
      try {
         return Class.forName(x0);
      } catch (ClassNotFoundException var2) {
         throw new NoClassDefFoundError(var2.getMessage());
      }
   }
}
