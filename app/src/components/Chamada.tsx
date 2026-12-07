'use client'
import type { AlunoResumo, ChamadaData } from "@/types/api";
import { apiError, errorResponse } from "@/utils/apiError";

import { useState, useEffect, useMemo } from "react";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Switch } from "@/components/ui/switch";
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from "@/components/ui/table";
import { Textarea } from "@/components/ui/textarea";
import { Popover, PopoverContent, PopoverTrigger } from "@/components/ui/popover";
import { toast } from "sonner";

import { Loader2, Users, ArrowLeft, CalendarIcon, AlertCircle } from "lucide-react";
import { format, isPast, startOfDay, isSameDay } from "date-fns";
import { ptBR } from "date-fns/locale";

import ChamadaCalendar from "./ChamadaCalendar";

import { 
  getChamadaPorTurmaEData, 
  registrarChamada, 
  getAlunosDaTurma 
} from "@/services/ChamadaService"; 

interface StudentAttendance {
    id: string;
    name: string; 
    isAbsent: boolean;
}

interface ChamadaProps {
  onBack: () => void;
  initialClass?: string; 
  onLogout?: () => void;
  onNavigateToDashboard?: (tab: string) => void;
  data?: Date; 
  descricao?: string; 
  
  turmaIdProp?: string;
  turmaNomeProp?: string;
  onSaveSuccess?: () => void;
}

export default function Chamada({ 
  onBack, 
  initialClass, 
  data: selectedDateProp,
  descricao: initialDescription,
  turmaIdProp,
  turmaNomeProp,
  onSaveSuccess,
}: ChamadaProps) {
  
  const [students, setStudents] = useState<StudentAttendance[]>([]);
  const [loadedRequest, setLoadedRequest] = useState<string | null>(null);
  const [isSaving, setIsSaving] = useState(false);
  
  const [selectedDate, setSelectedDate] = useState<Date>(selectedDateProp || new Date());
  const [descricaoAula, setDescricaoAula] = useState(initialDescription || "");
  
  const today = startOfDay(new Date());
  const isEditingPastDate = isPast(startOfDay(selectedDate)) && !isSameDay(selectedDate, today);
  
  const [savedAttendanceDates, setSavedAttendanceDates] = useState<string[]>([]);
  const savedDatesAsObjects = useMemo(() => {
    return savedAttendanceDates.map(dateStr => {
      const [year, month, day] = dateStr.split('-').map(Number);
      return new Date(year, month - 1, day);
    });
  }, [savedAttendanceDates]);


  const { turmaId, turmaNome } = useMemo(() => {
      if (turmaIdProp && turmaNomeProp) {
          return { 
              turmaId: String(turmaIdProp),
              turmaNome: turmaNomeProp 
          };
      }
      
      if (initialClass) {
          return { 
              turmaId: initialClass,
              turmaNome: "Turma Selecionada" 
          };
      }

      return { turmaId: undefined, turmaNome: "Turma Inválida" };
  }, [turmaIdProp, turmaNomeProp, initialClass]);


  const dateFormatted = format(selectedDate, "yyyy-MM-dd");
  const requestKey = `${turmaId}:${dateFormatted}`;
  const isLoading = loadedRequest !== requestKey;


  const loadAttendanceData = async () => {
    if (!turmaId) return;
    let isFound = false;
    let studentsFromApi: StudentAttendance[] = [];
    let description = initialDescription || "";
    
    try {
      const chamadaResponse: ChamadaData = await getChamadaPorTurmaEData(turmaId, dateFormatted);
      
      studentsFromApi = chamadaResponse.listaPresencas.map((p) => ({
        id: p.alunoId,
        name: p.alunoNome,
        // isAbsent é TRUE se o status for 'FALTA' (ou qualquer coisa que não seja 'PRESENTE')
        isAbsent: p.status !== 'PRESENTE', 
      }));
      isFound = true;

      description = chamadaResponse.descricao || initialDescription || "";

    } catch (error: unknown) {
      if (errorResponse(error)?.status === 404 || errorResponse(error)?.status === 204 || apiError(error).message?.includes("404")) {
          console.log("Chamada não encontrada. Carregando lista de alunos da turma.");
          isFound = false;
          description = initialDescription || "";
      } else {
        console.error("Erro ao carregar chamada existente:", error);
        toast.error("Erro ao carregar a chamada: " + (apiError(error).message || "Verifique a conexão."));
        return { students: studentsFromApi, description };
      }
    }

    if (!isFound) {
        try {
            const alunosResponse: AlunoResumo[] = await getAlunosDaTurma(turmaId);
            
            studentsFromApi = alunosResponse.map((aluno: AlunoResumo) => ({
              id: aluno.id,
              name: aluno.nome || aluno.name || "Aluno",
              isAbsent: false, // Define como PRESENTE por padrão (Switch ON)
            }));
            
        } catch (listError: unknown) {
            console.error("Erro ao buscar lista de alunos:", listError);
            toast.error("Erro ao carregar a lista de alunos: " + (apiError(listError).message || "Verifique a Turma."));
            studentsFromApi = [];
        }
    }

    return { students: studentsFromApi, description };
  };

  useEffect(() => {
    let active = true;
    loadAttendanceData().then(result => {
      if (!active) return;
      if (result) {
        setStudents(result.students);
        setDescricaoAula(result.description);
      }
      setLoadedRequest(requestKey);
    }).catch((error: unknown) => {
      if (!active) return;
      console.error("Erro ao carregar chamada:", error);
      setStudents([]);
      setDescricaoAula(initialDescription || "");
      setLoadedRequest(requestKey);
      toast.error("Erro ao carregar a chamada.");
    });
    return () => { active = false; };
  }, [turmaId, dateFormatted]);


  const handleAttendanceChange = (studentId: string, isPresent: boolean) => {
    const newIsAbsent = !isPresent; 

    setStudents(prevStudents => 
        prevStudents.map(student => 
            student.id === studentId ? { ...student, isAbsent: newIsAbsent } : student
        )
    );
  };


  const handleSaveChamada = async () => {
    if (!turmaId) return;
    if (!descricaoAula.trim()) {
      toast.error("Por favor, adicione uma descrição para a aula.");
      return;
    }

    setIsSaving(true);
    
    const requestBody = {
      descricao: descricaoAula, 
      presencas: students.map(student => ({
        alunoId: student.id,
        status: student.isAbsent ? 'FALTA' : 'PRESENTE', 
      }))
    };

    try {
      await registrarChamada(turmaId, dateFormatted, requestBody);
      
      toast.success("Chamada salva com sucesso!");
      
      if (onSaveSuccess) {
        onSaveSuccess(); 
      } else {
        setTimeout(() => {
          onBack(); 
        }, 1500);
      }

    } catch (error: unknown) {
      console.error("Erro ao salvar chamada:", error);
      toast.error(apiError(error).message || "Falha ao salvar a chamada. Tente novamente.");
    } finally {
      setIsSaving(false);
    }
  };

  const totalCount = students.length;
  const absentCount = students.filter(s => s.isAbsent).length;
  const presentCount = totalCount - absentCount;

  
  if (!turmaId) {
    return (
      <div className="flex min-h-screen bg-[#E5E5E5] items-center justify-center">
        <div className="text-red-500 p-6 rounded-xl bg-white shadow-lg border border-red-200">
            <AlertCircle className="h-6 w-6 text-red-500 mx-auto mb-2" />
            <p>Erro Crítico: ID da Turma não encontrado.</p>
            <p className="text-sm text-gray-500 mt-1">Verifique a rota ou a prop &apos;initialClass&apos;/&apos;turmaIdProp&apos;.</p>
        </div>
      </div>
    );
  }

  if (isLoading) {
    return (
      <div className="flex min-h-screen bg-[#E5E5E5] items-center justify-center">
        <Loader2 className="mr-2 h-8 w-8 animate-spin text-[#0D4F97]" />
        <div className="text-[#0D4F97] text-xl">Carregando Chamada...</div>
      </div>
    );
  }


  return (
    <div className="max-w-5xl mx-auto p-4">
      <Card className="rounded-xl border-2 border-[#B2D7EC] shadow-md bg-white">
        <CardHeader className="flex flex-col md:flex-row md:items-center justify-between gap-4">
          <div>
            <CardTitle className="text-[#0D4F97] text-2xl">Registro de Presença</CardTitle>
            <CardDescription className="text-[#222222] font-semibold text-lg">{turmaNome}</CardDescription>
          </div>
          <Button onClick={onBack} variant="outline" className="border-[#B2D7EC] text-[#0D4F97] hover:bg-[#B2D7EC]/20 h-12">
            <ArrowLeft className="mr-2 h-5 w-5" /> Voltar
          </Button>
        </CardHeader>
        
        <CardContent className="space-y-6">
          {isEditingPastDate && (
            <div className="rounded-xl border-2 border-[#FFD000] bg-[#FFD000]/10 p-4 flex gap-3 items-center">
              <AlertCircle className="text-[#0D4F97] h-5 w-5 flex-shrink-0" />
              <p className="text-[#0D4F97] text-sm">Visualizando/Editando chamada de: <strong>{format(selectedDate, "dd/MM/yyyy", { locale: ptBR })}</strong></p>
            </div>
          )}

          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
            <div className="rounded-xl border-2 border-[#B2D7EC] p-4 bg-[#F8FAFC]">
              <label className="text-[#0D4F97] text-sm font-bold flex items-center gap-2 mb-2">
                <CalendarIcon className="h-4 w-4" /> Data da Chamada
              </label>
              <Popover>
                <PopoverTrigger asChild>
                  <Button variant="outline" className="w-full justify-start border-[#B2D7EC] h-11 bg-white">
                    {format(selectedDate, "dd/MM/yyyy", { locale: ptBR })}
                  </Button>
                </PopoverTrigger>
                <PopoverContent className="w-auto p-0" align="start">
                  <ChamadaCalendar 
                    selected={selectedDate} 
                    onSelect={(d) => d && setSelectedDate(d)} 
                    savedDates={savedDatesAsObjects} 
                  />
                </PopoverContent>
              </Popover>
            </div>

            <div className="rounded-xl border-2 border-[#B2D7EC] p-4 bg-[#F8FAFC]">
              <label className="text-[#0D4F97] text-sm font-bold mb-2 block">Resumo da Aula</label>
              <Textarea 
                value={descricaoAula} 
                onChange={(e) => setDescricaoAula(e.target.value)} 
                placeholder="O que foi ensinado hoje?" 
                className="min-h-[44px] border-[#B2D7EC] bg-white text-[#222222]"
              />
            </div>
          </div>

          {/* Contador de Presença */}
          <div className="bg-[#B2D7EC]/20 rounded-xl p-3 flex justify-center items-center gap-2 text-[#0D4F97] font-semibold border border-[#B2D7EC]">
            <Users className="h-5 w-5" /> <strong>{presentCount}</strong> de <strong>{totalCount}</strong> presentes
          </div>

          {/* Tabela de Alunos */}
          {students.length > 0 ? (
            <div className="rounded-xl border-2 border-[#B2D7EC] overflow-hidden bg-white">
              <Table>
                <TableHeader className="bg-[#B2D7EC]/20">
                  <TableRow>
                    <TableHead className="text-[#0D4F97] font-bold text-lg">Nome do Aluno(a)</TableHead>
                    <TableHead className="text-center text-[#0D4F97] font-bold text-lg w-32">Presença</TableHead>
                  </TableRow>
                </TableHeader>
                <TableBody>
                  {students.map((student) => (
                    <TableRow key={student.id} className="hover:bg-[#B2D7EC]/5 border-b border-[#B2D7EC]/30">
                      <TableCell className="text-[#222222] font-medium text-lg">
                        {student.name}
                      </TableCell>
                      <TableCell className="text-center">
                        <div className="flex justify-center">
                          {/* Switch: ON (checked=true) = PRESENTE. OFF (checked=false) = FALTA/AUSENTE */}
                          <Switch
                            id={`student-${student.id}`}
                            checked={!student.isAbsent} 
                            onCheckedChange={(isPresent) =>
                              handleAttendanceChange(student.id, isPresent as boolean)
                            }
                            className="data-[state=checked]:bg-green-500 data-[state=unchecked]:bg-red-500" 
                          />
                        </div>
                      </TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </Table>
            </div>
          ) : (
            <div className="text-center py-8 text-[#222222]">
              Nenhum aluno encontrado para esta turma.
            </div>
          )}

          {/* Save Button */}
          <div className="flex justify-end pt-4">
            <Button
              onClick={handleSaveChamada}
              disabled={isSaving || students.length === 0 || !descricaoAula.trim()}
              className="h-12 min-w-[200px] justify-center bg-[#0D4F97] px-6 text-white hover:bg-[#FFD000] hover:text-[#0D4F97] font-semibold text-lg"
            >
              {isSaving ? (
                <>
                  <Loader2 className="mr-2 h-5 w-5 animate-spin" />
                  Salvando...
                </>
              ) : (
                "Salvar Chamada"
              )}
            </Button>
          </div>
        </CardContent>
      </Card>
    </div>
  );
}
