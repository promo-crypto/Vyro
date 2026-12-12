import React, { useCallback, useEffect, useState } from 'react';
import { View, Text, TextInput, Pressable, Alert, StyleSheet, ScrollView } from 'react-native';
import { StreamEngine, events, Destination, Platform } from '../native/StreamEngine';

const PLATFORMS: Platform[] = ['youtube', 'facebook', 'tiktok', 'x', 'custom'];

export default function LiveStudio() {
  const [dests, setDests] = useState<Destination[]>([]);
  const [platform, setPlatform] = useState<Platform>('youtube');
  const [url, setUrl] = useState('rtmps://');
  const [key, setKey] = useState('');
  const [state, setState] = useState('idle');
  const [kbps, setKbps] = useState(0);

  const refresh = useCallback(async () => setDests(await StreamEngine.listDestinations()), []);
  useEffect(() => {
    refresh();
    const a = events.addListener('onState', (e) => setState(e.state));
    const b = events.addListener('onBitrate', (e) => setKbps(Math.round(e.bps / 1000)));
    const c = events.addListener('onError', (e) => Alert.alert('Error', e.message));
    return () => { a.remove(); b.remove(); c.remove(); };
  }, [refresh]);

  const add = async () => {
    try { await StreamEngine.addDestination(platform, url, key); setKey(''); refresh(); }
    catch (e: any) { Alert.alert('ভুল', e.message); }
  };
  const start = async () => {
    try { await StreamEngine.requestStart('balanced'); }
    catch (e: any) { Alert.alert('লাইভ শুরু হয়নি', e.message); }
  };

  const locked = dests.length === 0; // UI gate
  const live = state === 'live' || state === 'connecting' || state === 'reconnecting';

  return (
    <ScrollView style={s.root} contentContainerStyle={{ padding: 20 }}>
      <Text style={s.h1}>VYRO STREAM</Text>
      <Text style={s.sub}>Professional Live Streaming Studio</Text>

      <Text style={s.h2}>স্ট্রিমিং প্ল্যাটফর্ম</Text>
      {dests.map(d => (
        <View key={d.id} style={s.row}>
          <Text style={s.t}>{d.platform.toUpperCase()}  {d.keyMasked}</Text>
          <Pressable onPress={async () => { await StreamEngine.removeDestination(d.id); refresh(); }}><Text style={{ color: '#f55' }}>মুছুন</Text></Pressable>
        </View>
      ))}
      <View style={s.row}>{PLATFORMS.map(p => (
        <Pressable key={p} onPress={() => setPlatform(p)} style={[s.chip, platform === p && s.chipOn]}><Text style={s.t}>{p}</Text></Pressable>))}
      </View>
      <TextInput style={s.in} value={url} onChangeText={setUrl} placeholder="RTMP URL" placeholderTextColor="#666" autoCapitalize="none" />
      <TextInput style={s.in} value={key} onChangeText={setKey} placeholder="Stream Key" placeholderTextColor="#666" secureTextEntry autoCapitalize="none" />
      <Pressable style={s.btnAlt} onPress={add}><Text style={s.t}>প্ল্যাটফর্ম যোগ করুন</Text></Pressable>

      {locked && <Text style={s.warn}>লাইভ শুরু করতে আগে একটি প্ল্যাটফর্ম যোগ করুন</Text>}
      <Pressable
        disabled={locked && !live}
        onPress={live ? StreamEngine.stop : start}
        style={[s.btn, locked && !live && { opacity: 0.35 }, live && { backgroundColor: '#e5484d' }]}>
        <Text style={s.btnT}>{live ? 'STOP LIVE' : 'START LIVE'}</Text>
      </Pressable>
      <Text style={s.sub}>অবস্থা: {state}  |  বিটরেট: {kbps} kbps</Text>
    </ScrollView>
  );
}

const s = StyleSheet.create({
  root: { flex: 1, backgroundColor: '#0B0B0F' },
  h1: { color: '#fff', fontSize: 28, fontWeight: '800' }, sub: { color: '#8b8b9a', marginVertical: 6 },
  h2: { color: '#00E5FF', fontSize: 16, marginTop: 20, marginBottom: 8 },
  row: { flexDirection: 'row', flexWrap: 'wrap', alignItems: 'center', justifyContent: 'space-between', marginVertical: 4 },
  t: { color: '#fff' }, in: { backgroundColor: '#1a1a22', color: '#fff', borderRadius: 10, padding: 12, marginVertical: 6 },
  chip: { backgroundColor: '#1a1a22', padding: 8, borderRadius: 16, margin: 3 }, chipOn: { backgroundColor: '#7C3AED' },
  btnAlt: { backgroundColor: '#2a2a35', padding: 14, borderRadius: 10, alignItems: 'center', marginVertical: 8 },
  btn: { backgroundColor: '#7C3AED', padding: 18, borderRadius: 14, alignItems: 'center', marginTop: 16 },
  btnT: { color: '#fff', fontWeight: '800', fontSize: 16 }, warn: { color: '#ffb020', marginTop: 12 },
});
