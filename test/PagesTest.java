package cn.shutong.tvreader;
public class PagesTest {
 public static void main(String[] args){int runs=0;
 for(int n=1;n<=250;n++)for(int h:new int[]{48,60,120,510})for(int cols=1;cols<=2;cols++){
  int[] y=new int[n+1];for(int i=1;i<=n;i++)y[i]=y[i-1]+25+i%13;
  Pages p=new Pages(y,h);int last=0;
  for(int i=0;i<p.starts.size();i++){
   int start=p.starts.get(i),end=i+1==p.starts.size()?n:p.starts.get(i+1);
   if(start!=last||end<=start||y[end]-y[start]>h)throw new AssertionError();
   for(int line=start;line<end;line++)if(p.at(line)!=i)throw new AssertionError();last=end;
  }
  if(last!=n)throw new AssertionError();int page=0;while(p.turn(page,1,cols)<p.starts.size())page=p.turn(page,1,cols);
  if(page!=(p.starts.size()-1)/cols*cols)throw new AssertionError();while(page>0)page=p.turn(page,-1,cols);if(page!=0)throw new AssertionError();runs++;
 }System.out.println(runs+" pagination cases OK");}
}