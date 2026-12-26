package id.dot.launcher;

/** Widget chooser search across widget label, application label and package. */
final class WidgetSearchIndex {
    private final SearchIndex widget,app,combined;
    WidgetSearchIndex(String widgetLabel,String appLabel,String packageName){
        widget=new SearchIndex(widgetLabel,"");
        app=new SearchIndex(appLabel,"");
        combined=new SearchIndex((widgetLabel==null?"":widgetLabel)+" "+(appLabel==null?"":appLabel),packageName);
    }
    int score(SearchIndex.Query query){
        if(query.empty())return 0;
        int w=widget.score(query),a=app.score(query),c=combined.score(query);
        int best=Integer.MAX_VALUE;
        if(w>=0)best=Math.min(best,w);
        if(a>=0)best=Math.min(best,a);
        if(c>=0)best=Math.min(best,c);
        return best==Integer.MAX_VALUE?-1:best;
    }
}
