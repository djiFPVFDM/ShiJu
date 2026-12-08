package cn.dayline.app;

final class QuoteText {
    static String attribution(Quote q){
        String author=q.author.trim(),source=q.source.trim();if(source.equals(author))source="";
        String value=author+(author.isEmpty()||source.isEmpty()?"":" · ")+source;return value.isEmpty()?"— 出处未注明":"— "+value;
    }
}
