var _yt_player={};(function(g){var window=this;
var meta={signatureTimestamp:20770},counter=0;
function U(){this.values={};}
U.prototype.set=function(k,v){this.values[k]=v;};
U.prototype.get=function(k){return this.values[k];};
U.prototype.finish=function(){var n=this.get('n');if(n)this.set('n',n.split('').reverse().join(''));};
function F(a,b,c){var u=new U(a,true);u.set("alr","yes");c&&u.set('s',c.split('').reverse().join(''));return u;}
})(_yt_player);
