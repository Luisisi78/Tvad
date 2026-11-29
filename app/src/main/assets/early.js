(function(){try{
var sa=Element.prototype.setAttribute;
Element.prototype.setAttribute=function(n,v){
  if(typeof n==='string'&&n.toLowerCase()==='sandbox'&&this.tagName==='IFRAME')return;
  return sa.call(this,n,v);};
function strip(n){if(n.tagName==='IFRAME'&&n.hasAttribute('sandbox'))n.removeAttribute('sandbox');}
new MutationObserver(function(ms){ms.forEach(function(m){
  if(m.type==='attributes')strip(m.target);
  else m.addedNodes.forEach(function(n){if(n.nodeType===1){strip(n);if(n.querySelectorAll)n.querySelectorAll('iframe[sandbox]').forEach(strip);}});
});}).observe(document,{subtree:true,childList:true,attributes:true,attributeFilter:['sandbox']});
window.open=function(){return null;};
function css(){var s=document.createElement('style');
 s.textContent='ins.adsbygoogle,[id^="google_ads"],[id^="div-gpt-ad"],iframe[src*="doubleclick"],iframe[src*="googlesyndication"],[class*="adsbox"],[class*="ad-banner"],[id*="ad-banner"]{display:none!important}';
 (document.head||document.documentElement).appendChild(s);}
if(document.documentElement)css();else document.addEventListener('DOMContentLoaded',css);
}catch(e){}})();
