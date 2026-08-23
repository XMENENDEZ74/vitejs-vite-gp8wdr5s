import React, { useState, useEffect } from 'react';
import { 
  ChevronDown, ChevronUp, Plus, X, FlaskConical, MapPin, 
  RefreshCw, Wifi, WifiOff, Search, Trash2, Edit2 
} from 'lucide-react';

import { initializeApp } from 'firebase/app';
import { getAuth, signInAnonymously, onAuthStateChanged, signInWithCustomToken } from 'firebase/auth';
import { 
  getFirestore, collection, onSnapshot, addDoc, 
  serverTimestamp, doc, updateDoc, deleteDoc 
} from 'firebase/firestore';

const firebaseConfig = JSON.parse(__firebase_config);
const app = initializeApp(firebaseConfig);
const auth = getAuth(app);
const db = getFirestore(app);
const appId = typeof __app_id !== 'undefined' ? __app_id : 'biblioteca-linhas-app';

const LineItem = ({ line, onEdit, onDelete, isProcessingId }) => {
  const [expanded, setExpanded] = useState(false);
  const isProcessing = isProcessingId === line.id;

  return (
    <div className="bg-white rounded-xl shadow-sm mb-3 overflow-hidden border border-gray-100 transition-all duration-200">
      <button
        className="w-full px-5 py-4 flex justify-between items-center focus:outline-none active:bg-gray-50"
        onClick={() => setExpanded(!expanded)}
      >
        <div className="flex items-center gap-3">
          <div className="bg-blue-100 p-2 rounded-lg text-blue-600">
            <FlaskConical size={20} />
          </div>
          <span className="font-bold text-gray-800 tracking-wide">{line.code}</span>
        </div>
        {expanded ? (
          <ChevronUp size={20} className="text-gray-400" />
        ) : (
          <ChevronDown size={20} className="text-gray-400" />
        )}
      </button>

      {expanded && (
        <div className="px-5 pb-4 pt-2 text-sm text-gray-600 bg-gray-50 border-t border-gray-100 animate-in slide-in-from-top-2 duration-200">
          <div className="flex items-start gap-2 mb-3">
            <MapPin size={16} className="text-gray-400 mt-0.5" />
            <p>
              <span className="font-semibold text-gray-700">Origem:</span> {line.origin}
            </p>
          </div>
          
          <div className="flex justify-end gap-2 pt-3 border-t border-gray-200/60 mt-2">
            <button 
              onClick={() => onEdit(line)}
              disabled={isProcessing}
              className="flex items-center gap-1.5 px-3 py-1.5 text-blue-600 bg-blue-50 hover:bg-blue-100 rounded-lg transition-colors disabled:opacity-50 font-medium"
            >
              <Edit2 size={14} />
              Editar
            </button>
            <button 
              onClick={() => onDelete(line.id)}
              disabled={isProcessing}
              className="flex items-center gap-1.5 px-3 py-1.5 text-red-600 bg-red-50 hover:bg-red-100 rounded-lg transition-colors disabled:opacity-50 font-medium"
            >
              {isProcessing ? <RefreshCw size={14} className="animate-spin" /> : <Trash2 size={14} />}
              Apagar
            </button>
          </div>
        </div>
      )}
    </div>
  );
};

export default function App() {
  const [lines, setLines] = useState([]);
  const [searchQuery, setSearchQuery] = useState('');
  
  const [isModalOpen, setIsModalOpen] = useState(false);
  const [newCode, setNewCode] = useState('');
  const [newOrigin, setNewOrigin] = useState('');
  const [editingId, setEditingId] = useState(null);
  
  const [user, setUser] = useState(null);
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState(null);
  const [isSaving, setIsSaving] = useState(false);
  const [processingId, setProcessingId] = useState(null);

  useEffect(() => {
    const initAuth = async () => {
      try {
        if (typeof __initial_auth_token !== 'undefined' && __initial_auth_token) {
          await signInWithCustomToken(auth, __initial_auth_token);
        } else {
          await signInAnonymously(auth);
        }
      } catch (err) {
        console.error("Erro na autenticação:", err);
        setError("Falha ao conectar.");
        setIsLoading(false);
      }
    };

    initAuth();

    const unsubscribe = onAuthStateChanged(auth, (currentUser) => {
      setUser(currentUser);
      if (!currentUser) setIsLoading(false);
    });

    return () => unsubscribe();
  }, []);

  useEffect(() => {
    if (!user) return;
    setIsLoading(true);
    
    const linesCollectionRef = collection(db, 'artifacts', appId, 'public', 'data', 'linhas_quimicas');
    
    const unsubscribe = onSnapshot(linesCollectionRef, (snapshot) => {
        const fetchedLines = [];
        snapshot.forEach((doc) => {
          fetchedLines.push({ id: doc.id, ...doc.data() });
        });
        
        fetchedLines.sort((a, b) => {
          const timeA = a.createdAt?.toMillis() || 0;
          const timeB = b.createdAt?.toMillis() || 0;
          return timeB - timeA;
        });

        setLines(fetchedLines);
        setIsLoading(false);
      }, (err) => {
        console.error("Erro ao buscar:", err);
        setError("Erro ao sincronizar.");
        setIsLoading(false);
      }
    );

    return () => unsubscribe();
  }, [user]);

  const handleSaveLine = async () => {
    if (!newCode.trim() || !newOrigin.trim() || !user) return;

    setIsSaving(true);
    try {
      if (editingId) {
        const lineDocRef = doc(db, 'artifacts', appId, 'public', 'data', 'linhas_quimicas', editingId);
        await updateDoc(lineDocRef, {
          code: newCode.trim().toUpperCase(),
          origin: newOrigin.trim()
        });
      } else {
        const linesCollectionRef = collection(db, 'artifacts', appId, 'public', 'data', 'linhas_quimicas');
        await addDoc(linesCollectionRef, {
          code: newCode.trim().toUpperCase(),
          origin: newOrigin.trim(),
          createdAt: serverTimestamp(),
          createdBy: user.uid
        });
      }
      
      closeModal();
    } catch (err) {
      console.error("Erro ao salvar:", err);
      setError("Erro ao salvar a linha.");
    } finally {
      setIsSaving(false);
    }
  };

  const handleDeleteLine = async (id) => {
    if (!window.confirm("Tem certeza que deseja apagar esta linha?")) return;
    
    setProcessingId(id);
    try {
      const lineDocRef = doc(db, 'artifacts', appId, 'public', 'data', 'linhas_quimicas', id);
      await deleteDoc(lineDocRef);
    } catch (err) {
      console.error("Erro ao apagar:", err);
      alert("Erro ao tentar apagar a linha.");
    } finally {
      setProcessingId(null);
    }
  };

  const openEditModal = (line) => {
    setNewCode(line.code);
    setNewOrigin(line.origin);
    setEditingId(line.id);
    setIsModalOpen(true);
  };

  const closeModal = () => {
    setNewCode('');
    setNewOrigin('');
    setEditingId(null);
    setIsModalOpen(false);
  };

  const filteredLines = lines.filter(line => 
    line.code.toLowerCase().includes(searchQuery.toLowerCase()) || 
    line.origin.toLowerCase().includes(searchQuery.toLowerCase())
  );

  return (
    <div className="min-h-screen bg-gray-200 flex justify-center font-sans">
      <div className="w-full max-w-md bg-gray-100 min-h-screen flex flex-col relative shadow-2xl sm:my-8 sm:h-[850px] sm:min-h-0 sm:rounded-[2.5rem] sm:border-[8px] sm:border-gray-900 overflow-hidden">
        
        <header className="bg-blue-600 text-white p-5 shadow-md flex justify-between items-center z-10">
          <h1 className="text-xl font-bold tracking-wide">Biblioteca de Linhas</h1>
          <div className="flex items-center gap-2">
            {isLoading ? (
              <RefreshCw size={18} className="animate-spin" />
            ) : error ? (
              <WifiOff size={18} className="text-red-200" title={error} />
            ) : (
              <div className="flex items-center gap-1 bg-blue-700 px-2 py-1 rounded-full text-xs">
                <Wifi size={14} />
                <span>Sincronizado</span>
              </div>
            )}
          </div>
        </header>

        <div className="px-4 pt-4 pb-2">
          <div className="relative">
            <Search className="absolute left-3 top-3.5 text-gray-400" size={18} />
            <input
              type="text"
              placeholder="Pesquisar código ou origem..."
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
              className="w-full pl-10 pr-4 py-3 bg-white border border-gray-200 rounded-xl focus:ring-2 focus:ring-blue-500 focus:outline-none shadow-sm transition-all"
            />
            {searchQuery && (
              <button 
                onClick={() => setSearchQuery('')}
                className="absolute right-3 top-3.5 text-gray-400 hover:text-gray-600"
              >
                <X size={16} />
              </button>
            )}
          </div>
        </div>

        <main className="flex-1 overflow-y-auto p-4 pb-24 pt-2">
          {isLoading && lines.length === 0 ? (
            <div className="flex justify-center items-center h-full">
              <RefreshCw size={32} className="text-blue-500 animate-spin opacity-50" />
            </div>
          ) : filteredLines.length === 0 ? (
            <div className="flex flex-col items-center justify-center h-[50vh] text-gray-400">
              <FlaskConical size={48} className="mb-4 opacity-50" />
              <p className="text-center font-medium">
                {searchQuery ? "Nenhuma linha encontrada." : "Nenhuma linha registada."}
              </p>
            </div>
          ) : (
            filteredLines.map(line => (
              <LineItem 
                key={line.id} 
                line={line} 
                onEdit={openEditModal}
                onDelete={handleDeleteLine}
                isProcessingId={processingId}
              />
            ))
          )}
        </main>

        <button
          className="absolute bottom-6 right-6 bg-blue-600 text-white p-4 rounded-2xl shadow-lg shadow-blue-600/30 hover:bg-blue-700 active:scale-95 transition-all z-10 disabled:bg-gray-400"
          onClick={() => setIsModalOpen(true)}
          disabled={!user || isLoading}
        >
          <Plus size={28} />
        </button>

        {isModalOpen && (
          <div className="absolute inset-0 z-20 flex flex-col justify-end sm:justify-center bg-black/60 backdrop-blur-sm p-0 sm:p-4 animate-in fade-in duration-200">
            <div className="absolute inset-0" onClick={() => !isSaving && closeModal()}></div>
            
            <div className="bg-white w-full rounded-t-3xl sm:rounded-3xl p-6 shadow-2xl relative z-30">
              <div className="flex justify-between items-center mb-6">
                <h2 className="text-xl font-bold text-gray-800">
                  {editingId ? "Editar Linha" : "Registar Nova Linha"}
                </h2>
                <button 
                  onClick={closeModal}
                  disabled={isSaving}
                  className="bg-gray-100 p-2 rounded-full text-gray-500 hover:text-gray-800 transition-colors disabled:opacity-50"
                >
                  <X size={20} />
                </button>
              </div>
              
              <div className="space-y-5">
                <div>
                  <label className="block text-sm font-semibold text-gray-700 mb-1.5 ml-1">
                    Código da Linha
                  </label>
                  <input
                    type="text"
                    className="w-full p-3.5 bg-gray-50 border border-gray-200 rounded-xl focus:ring-2 focus:ring-blue-500 uppercase"
                    placeholder="Ex: LFA05FR01"
                    value={newCode}
                    onChange={(e) => setNewCode(e.target.value)}
                    disabled={isSaving}
                  />
                </div>
                
                <div>
                  <label className="block text-sm font-semibold text-gray-700 mb-1.5 ml-1">
                    Origem / Setor
                  </label>
                  <input
                    type="text"
                    className="w-full p-3.5 bg-gray-50 border border-gray-200 rounded-xl focus:ring-2 focus:ring-blue-500"
                    placeholder="Ex: Setor de Mistura A"
                    value={newOrigin}
                    onChange={(e) => setNewOrigin(e.target.value)}
                    disabled={isSaving}
                  />
                </div>
                
                <button
                  className="w-full bg-blue-600 text-white font-bold py-4 rounded-xl mt-4 hover:bg-blue-700 active:scale-[0.98] transition-all flex justify-center items-center gap-2 disabled:bg-blue-400"
                  onClick={handleSaveLine}
                  disabled={!newCode.trim() || !newOrigin.trim() || isSaving}
                >
                  {isSaving ? (
                    <RefreshCw size={20} className="animate-spin" />
                  ) : (
                    <>
                      {editingId ? <Edit2 size={20} /> : <Plus size={20} />}
                      {editingId ? "Salvar Alterações" : "Salvar na Nuvem"}
                    </>
                  )}
                </button>
              </div>
            </div>
          </div>
        )}
      </div>
    </div>
  );
}