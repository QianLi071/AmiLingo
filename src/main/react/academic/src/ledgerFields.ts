import type { Domain } from './models';
export type Field = { key: string; label: string; type?: 'date' | 'number' | 'textarea'; required?: boolean; options?: [string, string][]; min?: number; max?: number };
export const titleKeys = { paper: 'title', patent: 'name', research: 'projectName' };
export const statuses: Record<Domain, [string, string][]> = {
  paper: [['WRITING','Writing'],['SUBMITTED','Submitted'],['ACCEPTED','Accepted'],['PUBLISHED','Published']],
  patent: [['APPLIED','Applied'],['SUBSTANTIVE_EXAM','Substantive examination'],['GRANTED','Granted'],['REJECTED','Rejected']],
  research: [['ONGOING','Ongoing'],['COMPLETED','Completed'],['SUSPENDED','Suspended']],
};
export const fields: Record<Domain, Field[]> = {
  paper: [
    {key:'title',label:'Paper title',required:true}, {key:'researchDirection',label:'Research direction'}, {key:'keywords',label:'Keywords'},
    {key:'topicBackground',label:'Topic background',type:'textarea'}, {key:'researchObjective',label:'Research objective',type:'textarea'},
    {key:'researchQuestion',label:'Research question',type:'textarea'}, {key:'topicSource',label:'Topic source'}, {key:'supervisor',label:'Supervisor'},
    {key:'expectedCompletionDate',label:'Expected completion date',type:'date'}, {key:'authorOrder',label:'Author order',type:'number',min:1},
    {key:'journal',label:'Journal / conference'}, {key:'level',label:'Venue tier'}, {key:'status',label:'Paper status',options:statuses.paper},
    {key:'submissionDate',label:'Submission date',type:'date'}, {key:'acceptanceDate',label:'Acceptance date',type:'date'},
    {key:'publicationDate',label:'Publication date',type:'date'}, {key:'doi',label:'DOI'},
  ],
  patent: [
    {key:'name',label:'Patent name',required:true}, {key:'type',label:'Patent type',options:[['INVENTION','Invention'],['UTILITY','Utility model'],['DESIGN','Design']]},
    {key:'technicalField',label:'Technical field'}, {key:'abstractText',label:'Abstract',type:'textarea'},
    {key:'applicationNumber',label:'Application number'}, {key:'grantNumber',label:'Grant number'}, {key:'inventorOrder',label:'Inventor order',type:'number',min:1},
    {key:'status',label:'Patent status',options:statuses.patent}, {key:'applicationDate',label:'Application date',type:'date'},
    {key:'acceptanceDate',label:'Acceptance date',type:'date'}, {key:'publicationDate',label:'Publication date',type:'date'},
    {key:'substantiveExamDate',label:'Examination date',type:'date'}, {key:'grantDate',label:'Grant date',type:'date'}, {key:'grantPublicationDate',label:'Grant publication date',type:'date'},
  ],
  research: [
    {key:'projectName',label:'Project name',required:true}, {key:'description',label:'Project description',type:'textarea'}, {key:'researchField',label:'Research field'},
    {key:'role',label:'My role'}, {key:'supervisor',label:'Supervisor'}, {key:'laboratory',label:'Laboratory'},
    {key:'startDate',label:'Start date',type:'date'}, {key:'endDate',label:'End date',type:'date'},
    {key:'status',label:'Project status',options:statuses.research}, {key:'progress',label:'Project progress (%)',type:'number',min:0,max:100},
    {key:'outcome',label:'Outcome description',type:'textarea'},
  ],
};
