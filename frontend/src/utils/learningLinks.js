const DOC_HOSTS=new Set(["docs.python.org","dev.java","git-scm.com","www.postgresql.org","developer.mozilla.org","react.dev","spring.io","developers.google.com","scikit-learn.org","pandas.pydata.org","docs.docker.com","cheatsheetseries.owasp.org","opendsa-server.cs.vt.edu","www.typescriptlang.org","openstax.org","matplotlib.org","kubernetes.io","docs.github.com","airflow.apache.org","spark.apache.org","opentelemetry.io","developer.android.com"]);
export function externalUrl(value,youtube=false){
  try{
    const url=new URL(value);
    if(url.protocol!=="https:"||url.username||url.password)return null;
    if(youtube)return url.hostname==="www.youtube.com"&&url.pathname==="/results"&&url.searchParams.has("search_query")?url.href:null;
    return DOC_HOSTS.has(url.hostname)?url.href:null;
  }catch{return null;}
}
export function focusedResource(cards,requested){
  return requested?cards.find(c=>c.title===requested||c.topic===requested)||null:null;
}
