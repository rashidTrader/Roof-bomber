// Roof Bomber – online layer on Firebase (Google sign-in, Firestore, Realtime Database).
// Gives the game the same small API it uses inside Claude: use('user' | 'db' | 'room').
(function(){
  var cfg=window.RB_CFG&&window.RB_CFG.firebase;
  if(!cfg||!window.firebase||String(cfg.apiKey).indexOf('PASTE')===0){console.warn('Roof Bomber: Firebase not configured – online is off');return}
  firebase.initializeApp(cfg);
  var auth=firebase.auth(),fs=firebase.firestore(),db=firebase.database();
  var TAB=Math.random().toString(36).slice(2,10)+Date.now().toString(36),offset=0;
  db.ref('.info/serverTimeOffset').on('value',function(s){offset=s.val()||0});
  var now=function(){return Date.now()+offset};
  auth.getRedirectResult().catch(function(){});
  var ready=new Promise(function(res){var off=auth.onAuthStateChanged(function(u){off();res(u)})});
  var pending=null;
  function getUser(){
    if(pending)return pending;
    pending=ready.then(function(){
      if(auth.currentUser)return auth.currentUser;
      var tapped=!navigator.userActivation||navigator.userActivation.isActive;
      if(!tapped)return null; // never open the Google window without a tap
      var p=new firebase.auth.GoogleAuthProvider();
      if(window.RBNative){if(!/apps\.googleusercontent\.com$/.test(window.RB_CFG.googleWebClientId||''))return null; // inside the Android app: Google's own account picker
        return new Promise(function(res){
          window.__rbNativeLogin=function(ok,v){window.__rbNativeLogin=null;
            if(!ok){console.warn('Google sign-in:',v);try{window.RB_LOGIN_ERR&&window.RB_LOGIN_ERR(v)}catch(e){}return res(null)}
            auth.signInWithCredential(firebase.auth.GoogleAuthProvider.credential(v)).then(function(r){res(r.user)},function(e){console.warn(e);res(null)})};
          window.RBNative.googleSignIn(window.RB_CFG.googleWebClientId);
        });
      }
      return auth.signInWithPopup(p).then(function(r){return r.user}).catch(function(e){
        if(e&&/popup|environment|operation-not-supported/.test(e.code||'')){auth.signInWithRedirect(p);return null}
        return null});
    }).then(function(u){pending=null;return u},function(){pending=null;return null});
    return pending;
  }
  function clean(o){return JSON.parse(JSON.stringify(o||{}))}
  function makeRoom(name,u){
    var base=db.ref('rooms/'+name),me=base.child('peers/'+TAB),pres={},subs=[];
    me.onDisconnect().remove();
    me.set({uid:u.uid,p:{},t:firebase.database.ServerValue.TIMESTAMP});
    return {
      presence:function(p){p=p||{};for(var k in p){if(p[k]===null||p[k]===undefined)delete pres[k];else pres[k]=p[k]}
        return me.set({uid:u.uid,p:clean(pres),t:firebase.database.ServerValue.TIMESTAMP})},
      onPeers:function(cb,err){var r=base.child('peers');
        var h=r.on('value',function(s){var v=s.val()||{},peers=[];
          for(var k in v){var x=v[k]||{};peers.push({peer:k,kind:'viewer',isMe:x.uid===u.uid,sameTab:k===TAB,presence:x.p||{}})}
          cb({peers:peers})},err||function(){});
        subs.push(function(){r.off('value',h)})},
      on:function(topic,cb,err){var q=base.child('m/'+topic).orderByChild('t').startAt(now()-1500);
        var h=q.on('child_added',function(s){var x=s.val()||{};cb({data:x.d,sameTab:x.tab===TAB,isMe:x.uid===u.uid})},err||function(){});
        subs.push(function(){q.off('child_added',h)})},
      emit:function(topic,d){var r=base.child('m/'+topic).push({d:clean(d),tab:TAB,uid:u.uid,t:firebase.database.ServerValue.TIMESTAMP});
        setTimeout(function(){r.remove().catch(function(){})},30000);return Promise.resolve(r)},
      join:function(code){return Promise.resolve(makeRoom('x_'+String(code).replace(/[.#$\[\]\/]/g,'_'),u))},
      leave:function(){subs.forEach(function(f){f()});subs.length=0;try{me.onDisconnect().cancel()}catch(e){}return me.remove()}
    };
  }
  window.RB_NET={
    use:function(kind){
      if(kind==='db')return getUser().then(function(u){return u?fs:null});
      if(kind==='user')return getUser().then(function(u){return u?{id:function(){return Promise.resolve(u.uid)},name:function(){return Promise.resolve(u.displayName||'')}}:null});
      if(kind==='room')return getUser().then(function(u){return u?makeRoom('lobby',u):null});
      return Promise.resolve(null)}
  };
})();
