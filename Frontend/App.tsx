import { TextEncoder, TextDecoder } from 'text-encoding';
import { useEffect, useRef, useState } from 'react';
import { Alert, FlatList, KeyboardAvoidingView, Platform, Pressable, SafeAreaView, StyleSheet, Text, TextInput, View } from 'react-native';
import { Client } from '@stomp/stompjs';
import { api, HOST, setToken, token } from './src/api';
import { decrypt, encrypt, setupKeys } from './src/crypto';

Object.assign(globalThis, { TextEncoder: globalThis.TextEncoder || TextEncoder, TextDecoder: globalThis.TextDecoder || TextDecoder });

const C = { navy: '#0E1538', card: '#1A2352', violet: '#7C4DFF', cyan: '#5CE1E6', text: '#F4F6FF', muted: '#9AA3CC' };
const fail = (e: any) => Alert.alert('Could not complete', e.message);

function Button({ title, onPress }: { title: string; onPress: () => void }) {
  return <Pressable style={s.button} onPress={onPress}><Text style={s.text}>{title}</Text></Pressable>;
}
const Input = (p: any) => <TextInput placeholderTextColor={C.muted} autoCapitalize="none" {...p} style={[s.input, p.style]} />;

function Auth({ onDone }: { onDone: (me: any) => void }) {
  const [mode, setMode] = useState<'login' | 'register' | 'otp'>('login');
  const [f, setF] = useState({ name: '', email: '', password: '', otp: '' });
  const set = (k: string) => (v: string) => setF({ ...f, [k]: v });
  const submit = async () => {
    try {
      const email = f.email.trim();
      if (mode === 'register') { await api('/api/auth/register', 'POST', { name: f.name, email, password: f.password }); setMode('otp'); }
      else if (mode === 'otp') { await api('/api/auth/verify-otp', 'POST', { email, otp: f.otp }); setMode('login'); }
      else {
        const me = await api('/api/auth/login', 'POST', { email, password: f.password });
        setToken(me.token);
        await setupKeys(me.userId);
        onDone(me);
      }
    } catch (e) { fail(e); }
  };
  return (
    <View style={s.auth}>
      <Text style={s.brand}>Connectly</Text>
      {mode === 'register' && <Input placeholder="Name" value={f.name} onChangeText={set('name')} />}
      <Input placeholder="Email" keyboardType="email-address" value={f.email} onChangeText={set('email')} />
      {mode === 'otp'
        ? <Input placeholder="6-digit code from email" keyboardType="number-pad" value={f.otp} onChangeText={set('otp')} />
        : <Input placeholder="Password" secureTextEntry value={f.password} onChangeText={set('password')} />}
      <Button title={{ login: 'Log in', register: 'Create account', otp: 'Verify email' }[mode]} onPress={submit} />
      <Text style={s.link} onPress={() => setMode(mode === 'login' ? 'register' : 'login')}>
        {mode === 'login' ? 'Create an account' : 'Back to log in'}
      </Text>
    </View>
  );
}

function Chats({ me, open }: { me: any; open: (c: any) => void }) {
  const [list, setList] = useState<any[]>([]);
  const [id, setId] = useState('');
  const load = async () => {
    const chats = await api('/api/chat/conversations');
    setList(await Promise.all(chats.map(async (c: any) => ({ ...c, preview: await decrypt(c.id, c.lastMessage) }))));
  };
  useEffect(() => { load().catch(fail); const t = setInterval(() => load().catch(() => {}), 5000); return () => clearInterval(t); }, []);
  const start = async () => {
    try {
      const user = await api(`/api/connect-id/search/${encodeURIComponent(id.trim())}`);
      open(await api(`/api/chat/conversations/${user.id}`, 'POST'));
    } catch (e) { fail(e); }
  };
  return (
    <View style={s.flex}>
      <Text style={s.title}>Chats</Text>
      <Text style={s.muted}>Your Connect ID: {me.connectId}</Text>
      <View style={s.row}><Input style={s.flex} placeholder="Friend's Connect ID" value={id} onChangeText={setId} /><Button title="Start chat" onPress={start} /></View>
      <FlatList data={list} keyExtractor={(c) => String(c.id)}
        ListEmptyComponent={<Text style={s.muted}>No chats yet. Enter a friend's Connect ID to start.</Text>}
        renderItem={({ item }) => (
          <Pressable style={s.card} onPress={() => open(item)}>
            <Text style={s.text}>{item.otherUserName}</Text>
            <Text style={s.muted} numberOfLines={1}>{item.preview}</Text>
          </Pressable>
        )} />
    </View>
  );
}

function Chat({ me, chat, back }: { me: any; chat: any; back: () => void }) {
  const [messages, setMessages] = useState<any[]>([]);
  const [text, setText] = useState('');
  const [typing, setTyping] = useState(false);
  const client = useRef<Client | null>(null);
  const send = (destination: string, body: object) => client.current?.publish({ destination, body: JSON.stringify(body) });

  const load = async () => {
    const page = await api(`/api/chat/conversations/${chat.id}/messages/page?page=0&size=50`);
    setMessages(await Promise.all(page.content.map(async (m: any) => ({ ...m, content: await decrypt(chat.id, m.content) }))));
    if (client.current?.connected) send('/app/chat.read', { conversationId: chat.id });
  };

  useEffect(() => {
    const stomp = new Client({
      // The backend checks Origin, so send one it allows.
      webSocketFactory: () => new (WebSocket as any)(`ws://${HOST}/ws`, ['v12.stomp'], { headers: { Origin: 'http://localhost:8080' } }),
      connectHeaders: { Authorization: `Bearer ${token}` },
      forceBinaryWSFrames: true,
      appendMissingNULLonIncoming: true,
      onConnect: () => {
        stomp.subscribe(`/topic/conversations/${chat.id}`, () => load().catch(() => {}));
        stomp.subscribe('/user/queue/message-status', () => load().catch(() => {}));
        stomp.subscribe('/user/queue/message-actions', () => load().catch(() => {}));
        stomp.subscribe('/user/queue/typing', (f) => { const e = JSON.parse(f.body); if (e.conversationId === chat.id) setTyping(e.typing); });
        stomp.subscribe('/user/queue/errors', (f) => Alert.alert('Not sent', JSON.parse(f.body).error));
        load().catch(fail);
      },
    });
    client.current = stomp;
    stomp.activate();
    return () => { stomp.deactivate(); };
  }, [chat.id]);

  const onType = (v: string) => {
    setText(v);
    if (client.current?.connected) send('/app/chat.typing', { conversationId: chat.id, typing: v.length > 0 });
  };
  const submit = async () => {
    const body = text.trim();
    if (!body) return;
    try {
      if (!client.current?.connected) throw new Error('Not connected yet. Try again.');
      send('/app/chat.send', { conversationId: chat.id, content: await encrypt(chat.id, chat.otherUserId, body) });
      onType('');
    } catch (e) { fail(e); }
  };

  return (
    <KeyboardAvoidingView style={s.flex} behavior={Platform.OS === 'ios' ? 'padding' : 'height'}>
      <Pressable onPress={back}><Text style={s.link}>Back to chats</Text></Pressable>
      <Text style={s.title}>{chat.otherUserName}</Text>
      <Text style={s.muted}>{typing ? 'typing…' : ' '}</Text>
      <FlatList inverted data={messages} keyExtractor={(m) => String(m.id)} renderItem={({ item }) => {
        const own = item.senderId === me.userId;
        return (
          <View style={[s.bubble, own ? s.own : s.other]}>
            <Text style={s.text}>{item.content}</Text>
            {own && <Text style={[s.status, item.status === 'READ' && { color: C.cyan }]}>{String(item.status).toLowerCase()}</Text>}
          </View>
        );
      }} />
      <View style={s.row}><Input style={s.flex} placeholder="Message" value={text} onChangeText={onType} /><Button title="Send" onPress={submit} /></View>
    </KeyboardAvoidingView>
  );
}

export default function App() {
  const [me, setMe] = useState<any>(null);
  const [chat, setChat] = useState<any>(null);
  const logout = async () => {
    try { await api('/api/account/logout', 'POST'); setToken(''); setMe(null); setChat(null); } catch (e) { fail(e); }
  };
  return (
    <SafeAreaView style={s.screen}>
      {!me ? <Auth onDone={setMe} />
        : chat ? <Chat me={me} chat={chat} back={() => setChat(null)} />
        : <><Chats me={me} open={setChat} /><Text style={s.link} onPress={logout}>Log out</Text></>}
    </SafeAreaView>
  );
}

const s = StyleSheet.create({
  screen: { flex: 1, backgroundColor: C.navy, paddingTop: Platform.OS === 'android' ? 36 : 0 },
  flex: { flex: 1, paddingHorizontal: 8 },
  auth: { flex: 1, justifyContent: 'center', padding: 24, gap: 12 },
  brand: { color: C.cyan, fontSize: 40, fontWeight: '800', marginBottom: 16 },
  title: { color: C.text, fontSize: 24, fontWeight: '700' },
  text: { color: C.text, fontSize: 16 },
  muted: { color: C.muted, marginVertical: 4 },
  link: { color: C.cyan, paddingVertical: 12, textAlign: 'center' },
  row: { flexDirection: 'row', gap: 8, paddingVertical: 8 },
  input: { backgroundColor: C.card, color: C.text, borderRadius: 12, padding: 12 },
  button: { backgroundColor: C.violet, borderRadius: 12, padding: 14, alignItems: 'center' },
  card: { backgroundColor: C.card, borderRadius: 16, padding: 16, marginVertical: 4 },
  bubble: { maxWidth: '80%', borderRadius: 18, padding: 12, marginVertical: 3 },
  own: { alignSelf: 'flex-end', backgroundColor: C.violet, borderBottomRightRadius: 4 },
  other: { alignSelf: 'flex-start', backgroundColor: C.card, borderBottomLeftRadius: 4 },
  status: { color: C.text, opacity: 0.8, fontSize: 11, alignSelf: 'flex-end' },
});
