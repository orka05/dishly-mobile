// Local fixtures only. Never read cloud credentials or accept a remote host.
import assert from 'node:assert/strict';
const auth = 'http://127.0.0.1:9099/identitytoolkit.googleapis.com/v1/accounts:';
const db = 'http://127.0.0.1:8080/v1/projects/demo-dishly/databases/(default)/documents';
const password = 'local-dishly';
const headers = token => ({'Content-Type': 'application/json', ...(token && {Authorization: 'Bearer ' + token})});

async function request(url, method, body, token) {
    const res = await fetch(url, {method, headers: headers(token), body: JSON.stringify(body)});
    const result = await res.json();
    assert.equal(res.status, 200, JSON.stringify(result.error));
    return result;
}

async function login(role) {
    const data = {email: role + '@dishly.test', password, returnSecureToken: true};
    const url = action => auth + action + '?key=demo-dishly';
    const signup = await fetch(url('signUp'), {method: 'POST', headers: headers(), body: JSON.stringify(data)});
    const result = await signup.json();
    if (!signup.ok && result.error.message !== 'EMAIL_EXISTS') throw Error(result.error.message);
    const user = await request(url('signInWithPassword'), 'POST', data);
    await request(url('update'), 'POST', {
        localId: user.localId, customAttributes: JSON.stringify({admin: role === 'admin'})
    }, 'owner');
}

await login('admin');
await login('user');
const value = v => v === null ? {nullValue: null} : typeof v === 'boolean' ? {booleanValue:v}
    : typeof v === 'number' ? {integerValue:String(v)} : {stringValue:v};
const fields = data => Object.fromEntries(Object.entries(data).map(([k,v]) => [k,value(v)]));
const path = p => db + '/' + p;
async function seed(p, data) {
    const exists = await fetch(path(p), {headers:headers('owner')});
    if (exists.ok) return;
    assert.equal(exists.status,404);
    await request(path(p),'PATCH',{fields:data},'owner');
}

const groups = {
    meal: ['Breakfast','Main courses','Dinner','Lunch'],
    dish: ['Burger','Meat dish','Vegetable dish','Soup','Pizza'],
    diet: ['Chrono diet','Vegetarian','Vegan'],
    ingredient: ['Dairy products','Fish','Fruit','Grains','Meat','Spices','Tree nuts','Vegetables'],
    allergen: ['Celery','Crustaceans','Eggs','Gluten','Milk','Molluscs','Peanuts','Tree nuts','Soy']
};
for (const [group, names] of Object.entries(groups)) {
    for (const [i, name] of names.entries()) {
        const id = group + i;
        const current = await fetch(path('catalog/' + id), {headers:headers('owner')});
        if (current.ok) continue;
        const data = {group, name, folded:name.toLowerCase(), suggestionId:null, active:true};
        if (name === 'Milk') Object.assign(data,{usageCount:42, examples:'Milk, cheese, cream'});
        if (name === 'Dairy products') Object.assign(data,{usageCount:42, examples:'Milk, cheese, yogurt'});
        await seed('catalog/' + id, {...fields(data), updatedAt:{timestampValue:new Date().toISOString()}});
        await seed('catalogNames/' + group + ':' + encodeURIComponent(name.toLowerCase()), fields({itemId:id}));
    }
}
await seed('catalogSuggestions/oat',fields({group:'ingredient',name:'Plant-based drinks',detail:'Oat drink',itemId:null}));
await seed('catalogSuggestions/dish',fields({group:'dish',name:'Stew',detail:'Goulash',itemId:null}));

console.log('Local fixtures ready.');
